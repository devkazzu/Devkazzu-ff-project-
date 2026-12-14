package dev.kazzu.godpanel.ui.views

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import dev.kazzu.godpanel.core.CrosshairConfig

/**
 * Draws a [CrosshairConfig] onto any [Canvas]. Shared by the Crosshair
 * Studio preview and the floating overlay so both always look identical.
 *
 * @param densityPx screen density (px per dp) used to convert dp values.
 */
object CrosshairRenderer {

    fun draw(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        densityPx: Float,
        config: CrosshairConfig
    ) {
        val color = config.resolvedColor()
        val outlineColor = if (config.outline) {
            (color and 0x00FFFFFF) or (0xB3000000.toInt())
        } else {
            Color.TRANSPARENT
        }

        val stroke = config.thickness * densityPx
        val arm = config.armLength * densityPx
        val gap = config.gap * densityPx
        val ox = config.offsetX * densityPx
        val oy = config.offsetY * densityPx
        val cx = centerX + ox
        val cy = centerY + oy

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.BUTT
        }
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke + 2f * densityPx
            strokeCap = Paint.Cap.BUTT
            this.color = outlineColor
        }

        val drawArms = config.style == CrosshairConfig.Style.CROSS ||
            config.style == CrosshairConfig.Style.T_SHAPE

        if (drawArms && arm > 0f) {
            val segments = if (config.style == CrosshairConfig.Style.T_SHAPE) {
                // T-shape: horizontal bar + lower vertical arm only.
                arrayOf(
                    floatArrayOf(cx - gap - arm, cy, cx - gap, cy),
                    floatArrayOf(cx + gap, cy, cx + gap + arm, cy),
                    floatArrayOf(cx, cy + gap, cx, cy + gap + arm)
                )
            } else {
                arrayOf(
                    floatArrayOf(cx, cy - gap - arm, cx, cy - gap),
                    floatArrayOf(cx, cy + gap, cx, cy + gap + arm),
                    floatArrayOf(cx - gap - arm, cy, cx - gap, cy),
                    floatArrayOf(cx + gap, cy, cx + gap + arm, cy)
                )
            }
            if (config.outline) {
                strokePaint.color = outlineColor
                segments.forEach { s -> canvas.drawLine(s[0], s[1], s[2], s[3], outlinePaint) }
            }
            strokePaint.color = color
            segments.forEach { s -> canvas.drawLine(s[0], s[1], s[2], s[3], strokePaint) }
        }

        if (config.style == CrosshairConfig.Style.CIRCLE) {
            val radius = gap + arm
            if (config.outline) {
                strokePaint.color = outlineColor
                canvas.drawCircle(cx, cy, radius, outlinePaint)
            }
            strokePaint.color = color
            canvas.drawCircle(cx, cy, radius, strokePaint)
        }

        if (config.dot || config.style == CrosshairConfig.Style.DOT) {
            val dotRadius = when (config.style) {
                CrosshairConfig.Style.DOT -> (gap + arm).coerceAtLeast(stroke * 1.5f)
                else -> stroke * 1.4f
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                this.color = color
            }
            if (config.outline) {
                val dotOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    this.color = outlineColor
                }
                canvas.drawCircle(cx, cy, dotRadius + densityPx, dotOutline)
            }
            canvas.drawCircle(cx, cy, dotRadius, dotPaint)
        }
    }
}
