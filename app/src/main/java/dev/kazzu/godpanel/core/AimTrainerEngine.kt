package dev.kazzu.godpanel.core

import kotlin.random.Random

/**
 * Pure game logic for the Aim Training mini tool.
 *
 * The engine never touches the Android framework: the view feeds it touch
 * events and a clock, and receives targets to draw. This makes hit detection,
 * scoring and reaction tracking fully unit-testable.
 */
class AimTrainerEngine(
    private val random: Random = Random.Default,
    val config: Config = Config()
) {

    data class Config(
        /** Session length in milliseconds. */
        val sessionDurationMs: Long = 30_000,
        /** Target lifetime before it counts as a miss. */
        val targetLifetimeMs: Long = 1_500,
        /** Radius of a target in normalised 0..1 coordinates. */
        val targetRadius: Double = 0.07,
        /** Points awarded per hit (streak bonus is added on top). */
        val baseHitScore: Int = 100,
        /** Points removed per miss / expiry. */
        val missPenalty: Int = 25,
        /** Keep at most one target on screen at a time. */
        val simultaneousTargets: Int = 1
    )

    data class Target(
        val id: Int,
        val cx: Double,
        val cy: Double,
        val radius: Double,
        val spawnedAtMs: Long
    )

    enum class Outcome { HIT, MISS, EXPIRED, NONE }

    data class Shot(
        val outcome: Outcome,
        val targetId: Int?,
        val reactionMs: Double?
    )

    private var nextTargetId = 0
    private var activeTarget: Target? = null
    private var sessionStartedAtMs: Long? = null

    var hits = 0
        private set
    var misses = 0
        private set
    var score = 0
        private set
    var currentStreak = 0
        private set
    var bestStreak = 0
        private set

    private val reactionSamples = mutableListOf<Double>()

    val isRunning: Boolean get() = sessionStartedAtMs != null
    val target: Target? get() = activeTarget

    fun start(nowMs: Long) {
        require(!isRunning) { "session already running" }
        sessionStartedAtMs = nowMs
        hits = 0; misses = 0; score = 0; currentStreak = 0; bestStreak = 0
        reactionSamples.clear()
        activeTarget = null
        spawn(nowMs)
    }

    /** Spawns a target at a random position inside the safe play area. */
    fun spawn(nowMs: Long) {
        val r = config.targetRadius
        // Keep targets fully inside the 0..1 field.
        val cx = r + random.nextDouble() * (1.0 - 2 * r)
        val cy = r + random.nextDouble() * (1.0 - 2 * r)
        nextTargetId += 1
        activeTarget = Target(nextTargetId, cx, cy, r, nowMs)
    }

    /**
     * Registers a tap at normalised coordinates (x, y in 0..1).
     * Reports [Outcome.NONE] when no target is active or the session is idle.
     */
    fun tap(x: Double, y: Double, nowMs: Long): Shot {
        if (!isRunning) return Shot(Outcome.NONE, null, null)
        val t = activeTarget ?: return Shot(Outcome.NONE, null, null)

        val dx = x - t.cx
        val dy = y - t.cy
        val hit = (dx * dx + dy * dy) <= t.radius * t.radius

        return if (hit) {
            val reaction = (nowMs - t.spawnedAtMs).toDouble()
            reactionSamples += reaction
            hits += 1
            currentStreak += 1
            if (currentStreak > bestStreak) bestStreak = currentStreak
            // Streak bonus: +10 points per consecutive hit beyond the first.
            score += config.baseHitScore + (currentStreak - 1) * 10
            spawn(nowMs)
            Shot(Outcome.HIT, t.id, reaction)
        } else {
            registerMiss(nowMs)
            spawn(nowMs)
            Shot(Outcome.MISS, t.id, null)
        }
    }

    /**
     * Advances the clock: expires the active target when its lifetime ran out
     * and ends the session when [config.sessionDurationMs] elapsed.
     * Returns true while the session is still running.
     */
    fun tick(nowMs: Long): Boolean {
        val started = sessionStartedAtMs ?: return false
        if (nowMs - started >= config.sessionDurationMs) return false

        val t = activeTarget
        if (t != null && nowMs - t.spawnedAtMs >= config.targetLifetimeMs) {
            registerMiss(nowMs)
            spawn(nowMs)
        }
        return true
    }

    private fun registerMiss(nowMs: Long) {
        misses += 1
        currentStreak = 0
        score = (score - config.missPenalty).coerceAtLeast(0)
        activeTarget = null
    }

    /** Ends the session and returns the aggregated result. */
    fun finish(nowMs: Long): AimSessionResult {
        val started = sessionStartedAtMs ?: nowMs
        sessionStartedAtMs = null
        activeTarget = null
        val elapsed = (nowMs - started).coerceAtLeast(0)
        return AimSessionResult(
            hits = hits,
            misses = misses,
            totalShots = hits + misses,
            bestStreak = bestStreak,
            averageReactionMs = if (reactionSamples.isEmpty()) 0.0 else reactionSamples.average(),
            bestReactionMs = reactionSamples.minOrNull() ?: 0.0,
            score = score,
            elapsedMs = elapsed
        )
    }

    fun currentTarget(nowMs: Long): Target? {
        val t = activeTarget ?: return null
        return if (nowMs - t.spawnedAtMs >= config.targetLifetimeMs) null else t
    }

    fun remainingMs(nowMs: Long): Long {
        val started = sessionStartedAtMs ?: return 0
        return (config.sessionDurationMs - (nowMs - started)).coerceAtLeast(0)
    }

    /** Rolling average reaction time of the current session (ms). */
    fun reactionAverageMs(): Double =
        if (reactionSamples.isEmpty()) 0.0 else reactionSamples.average()

    /** Best (fastest) reaction time of the current session (ms). */
    fun reactionBestMs(): Double = reactionSamples.minOrNull() ?: 0.0
}
