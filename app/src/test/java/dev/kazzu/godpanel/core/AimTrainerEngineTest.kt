package dev.kazzu.godpanel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AimTrainerEngineTest {

    private fun engine(config: AimTrainerEngine.Config = AimTrainerEngine.Config()) =
        AimTrainerEngine(random = Random(42), config = config)

    @Test
    fun `start spawns a target and marks the session running`() {
        val e = engine()
        e.start(nowMs = 0)
        assertTrue(e.isRunning)
        assertNotNull(e.target)
        assertEquals(1, e.target!!.id)
    }

    @Test
    fun `tapping the target centre counts as a hit and respawns`() {
        val e = engine()
        e.start(0)
        val t = e.target!!
        val shot = e.tap(t.cx, t.cy, nowMs = 300)
        assertEquals(AimTrainerEngine.Outcome.HIT, shot.outcome)
        assertEquals(300.0, shot.reactionMs!!, 1e-9)
        assertEquals(1, e.hits)
        assertEquals(0, e.misses)
        assertEquals(100, e.score)
        assertNotNull("target must respawn after a hit", e.target)
        assertTrue(e.target!!.id > t.id)
    }

    @Test
    fun `tapping far away counts as a miss and resets the streak`() {
        val e = engine()
        e.start(0)
        val t = e.target!!
        // Tap the opposite corner of the field (guaranteed outside the radius).
        val x = if (t.cx > 0.5) 0.01 else 0.99
        val y = if (t.cy > 0.5) 0.01 else 0.99
        val shot = e.tap(x, y, nowMs = 100)
        assertEquals(AimTrainerEngine.Outcome.MISS, shot.outcome)
        assertEquals(1, e.misses)
        assertEquals(0, e.currentStreak)
        assertEquals(0, e.score) // 0 - 25 clamped to 0
        assertNotNull("a fresh target appears after a miss", e.target)
    }

    @Test
    fun `streak bonus increases the score of consecutive hits`() {
        val e = engine()
        e.start(0)
        var now = 100L
        repeat(3) {
            val t = e.target!!
            e.tap(t.cx, t.cy, now)
            now += 100
        }
        // 100 + (100+10) + (100+20) = 330
        assertEquals(330, e.score)
        assertEquals(3, e.bestStreak)
    }

    @Test
    fun `expired target registers a miss on tick`() {
        val e = engine(config = AimTrainerEngine.Config(targetLifetimeMs = 500))
        e.start(0)
        val stillRunning = e.tick(nowMs = 600)
        assertTrue(stillRunning)
        assertEquals(1, e.misses)
        assertNotNull(e.target)
    }

    @Test
    fun `session ends after the configured duration`() {
        val e = engine(config = AimTrainerEngine.Config(sessionDurationMs = 1_000))
        e.start(0)
        assertTrue(e.tick(500))
        assertFalse(e.tick(1_000))
        val result = e.finish(1_200)
        assertEquals(1_200, result.elapsedMs)
        assertFalse(e.isRunning)
    }

    @Test
    fun `finish aggregates accuracy and reaction times`() {
        val e = engine()
        e.start(0)
        val t1 = e.target!!
        e.tap(t1.cx, t1.cy, 400)
        val t2 = e.target!!
        val x = if (t2.cx > 0.5) 0.0 else 1.0
        e.tap(x, x, 500)
        val result = e.finish(2_000)
        assertEquals(1, result.hits)
        assertEquals(1, result.misses)
        assertEquals(2, result.totalShots)
        assertEquals(50.0, result.accuracy, 1e-9)
        assertEquals(400.0, result.averageReactionMs, 1e-9)
        assertEquals(75, result.score) // hit +100, miss −25
    }

    @Test
    fun `taps are ignored when the session is idle`() {
        val e = engine()
        val shot = e.tap(0.5, 0.5, 100)
        assertEquals(AimTrainerEngine.Outcome.NONE, shot.outcome)
        assertFalse(e.isRunning)
        assertNull(e.target)
    }

    @Test
    fun `targets always spawn fully inside the field`() {
        val e = engine(config = AimTrainerEngine.Config(targetRadius = 0.2))
        e.start(0)
        repeat(50) {
            val t = e.target!!
            assertTrue(t.cx >= t.radius && t.cx <= 1.0 - t.radius)
            assertTrue(t.cy >= t.radius && t.cy <= 1.0 - t.radius)
            e.tap(t.cx, t.cy, 50)
        }
    }
}
