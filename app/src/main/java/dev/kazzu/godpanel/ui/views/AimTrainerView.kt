package dev.kazzu.godpanel.ui.views

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.AimTrainerEngine

/**
 * Rendering surface for the Aim Training mini tool.
 *
 * Owns an [AimTrainerEngine], drives its clock from the draw loop and
 * forwards taps in normalised coordinates. The fragment subscribes to
 * [onFrame] for HUD updates and to [onSessionEnded] for the result dialog.
 */
class AimTrainerView(context: Context) : View(context) {

    var engine: AimTrainerEngine = AimTrainerEngine()
        private set

    /** Called every frame while a session runs (score, time, …). */
    var onFrame: (() -> Unit)? = null

    /** Called once when the configured session duration elapsed. */
    var onSessionEnded: (() -> Unit)? = null

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = ContextCompat.getColor(context, R.color.dk_red_primary)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.dk_red_dim)
    }
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.dk_red_primary)
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = 0x12FFFFFF
    }
    private val idlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x88FFFFFF.toInt()
        textAlign = Paint.Align.CENTER
    }

    private var idleMessage: String = context.getString(R.string.aim_start)

    fun setIdleMessage(message: String) {
        idleMessage = message
        invalidate()
    }

    /** Recreates the engine so sessions stay independent. */
    fun prepareSession(radiusFraction: Double) {
        engine = AimTrainerEngine(
            config = AimTrainerEngine.Config(targetRadius = radiusFraction)
        )
        invalidate()
    }

    fun startSession(durationMs: Long) {
        prepareSession(engine.config.targetRadius)
        engine.start(SystemClock.uptimeMillis())
        invalidate()
    }

    /** Ends the running session and returns the aggregated result. */
    fun finishSession(): dev.kazzu.godpanel.core.AimSessionResult? =
        if (engine.isRunning) engine.finish(SystemClock.uptimeMillis()) else null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return true
        if (!engine.isRunning || width == 0 || height == 0) return true
        val x = (event.x / width).coerceIn(0f, 1f).toDouble()
        val y = (event.y / height).coerceIn(0f, 1f).toDouble()
        engine.tap(x, y, SystemClock.uptimeMillis())
        onFrame?.invoke()
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Background grid
        val step = minOf(w, h) / 12f
        var x = 0f
        while (x < w) { canvas.drawLine(x, 0f, x, h, gridPaint); x += step }
        var y = 0f
        while (y < h) { canvas.drawLine(0f, y, w, y, gridPaint); y += step }

        if (!engine.isRunning) {
            idlePaint.textSize = minOf(w, h) * 0.055f
            canvas.drawText(idleMessage, w / 2f, h / 2f, idlePaint)
            return
        }

        val now = SystemClock.uptimeMillis()
        val running = engine.tick(now)
        if (!running) {
            onSessionEnded?.invoke()
            return
        }

        engine.target?.let { target ->
            val cx = target.cx.toFloat() * w
            val cy = target.cy.toFloat() * h
            val r = target.radius.toFloat() * minOf(w, h)
            canvas.drawCircle(cx, cy, r, fillPaint)
            canvas.drawCircle(cx, cy, r, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.28f, innerPaint)
        }

        onFrame?.invoke()
        postInvalidateOnAnimation()
    }
}
