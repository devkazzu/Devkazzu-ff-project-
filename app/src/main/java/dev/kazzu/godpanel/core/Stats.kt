package dev.kazzu.godpanel.core

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Aggregation helpers for frame timing, touch latency and reaction samples.
 * Pure Kotlin so the FPS / Touch Test modules are unit-testable.
 */
class RunningStats(private val capacity: Int = 240) {

    private val samples = ArrayDeque<Double>(capacity)

    val count: Int get() = samples.size

    fun add(sampleMs: Double) {
        if (sampleMs < 0 || sampleMs.isNaN()) return
        if (samples.size >= capacity) samples.removeFirst()
        samples.addLast(sampleMs)
    }

    fun clear() = samples.clear()

    fun average(): Double = if (samples.isEmpty()) 0.0 else samples.average()

    fun minimum(): Double = samples.minOrNull() ?: 0.0

    fun maximum(): Double = samples.maxOrNull() ?: 0.0

    /** 95th percentile (latency / frame-time budget indicator). */
    fun percentile(p: Double): Double {
        if (samples.isEmpty()) return 0.0
        require(p in 0.0..1.0) { "percentile must be within 0..1" }
        val sorted = samples.sorted()
        val index = ceil(p * sorted.size).toInt().coerceIn(1, sorted.size) - 1
        return sorted[index]
    }

    /** Instantaneous FPS derived from a frame time in milliseconds. */
    fun currentFps(frameTimeMs: Double): Int =
        if (frameTimeMs <= 0) 0 else (1000.0 / frameTimeMs).roundToInt()

    /** Average FPS over the retained window. */
    fun averageFps(): Int {
        val avg = average()
        return if (avg <= 0) 0 else (1000.0 / avg).roundToInt()
    }

    fun snapshot(): List<Double> = samples.toList()
}

/** Session result of the Aim Training mini tool. */
data class AimSessionResult(
    val hits: Int,
    val misses: Int,
    val totalShots: Int,
    val bestStreak: Int,
    val averageReactionMs: Double,
    val bestReactionMs: Double,
    val score: Int,
    val elapsedMs: Long
) {
    val accuracy: Double
        get() = if (totalShots == 0) 0.0 else hits.toDouble() / totalShots * 100.0

    val hitsPerSecond: Double
        get() = if (elapsedMs <= 0) 0.0 else hits * 1000.0 / elapsedMs
}
