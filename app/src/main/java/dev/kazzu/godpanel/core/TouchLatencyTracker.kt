package dev.kazzu.godpanel.core

import android.view.MotionEvent
import android.view.Choreographer

/**
 * Touch-to-display latency estimator.
 *
 * For every significant [MotionEvent] the tracker records the kernel input
 * timestamp (`event.eventTime`) and pairs it with the next frame committed
 * by [Choreographer]. The difference approximates how long the tap takes to
 * reach pixels on screen (input queue + up to one vsync + render).
 *
 * This is an estimate: it includes frame quantisation, which is exactly what
 * a gamer perceives as touch response.
 */
class TouchLatencyTracker : Choreographer.FrameCallback {

    fun interface Listener {
        fun onLatency(sampleMs: Double, averageMs: Double, samples: Int)
    }

    private var pendingEventNanos = 0L
    private var pendingEventAction = -1
    private var choreographer: Choreographer? = null
    private val samples = RunningStats(capacity = 120)
    private val listeners = linkedSetOf<Listener>()

    val averageMs: Double get() = samples.average()
    val sampleCount: Int get() = samples.count
    val stats: RunningStats get() = samples

    fun addListener(l: Listener) { listeners += l }
    fun removeListener(l: Listener) { listeners -= l }

    /** Feed every touch event from the test surface. */
    fun onEvent(event: MotionEvent) {
        val action = event.actionMasked
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_UP) return
        pendingEventNanos = event.eventTime
        pendingEventAction = action
        if (choreographer == null) {
            choreographer = Choreographer.getInstance()
        }
        choreographer?.postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        val pending = pendingEventNanos
        if (pending != 0L) {
            // frameTimeNanos is the vsync the frame is rendered for; the frame
            // becomes visible right after this tick, so it is our best proxy
            // for "pixels changed".
            val latencyMs = (frameTimeNanos - pending) / 1_000_000.0
            if (latencyMs in 0.0..1_000.0) {
                stats.add(latencyMs)
                val avg = stats.average()
                listeners.toList().forEach { it.onLatency(latencyMs, avg, stats.count) }
            }
            pendingEventNanos = 0L
            pendingEventAction = -1
        }
    }

    fun reset() {
        stats.clear()
        pendingEventNanos = 0L
        listeners.toList().forEach { it.onLatency(0.0, 0.0, 0) }
    }
}
