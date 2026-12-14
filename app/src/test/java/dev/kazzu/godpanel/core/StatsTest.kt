package dev.kazzu.godpanel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {

    @Test
    fun `average of retained samples`() {
        val s = RunningStats()
        s.add(10.0); s.add(20.0); s.add(30.0)
        assertEquals(20.0, s.average(), 1e-9)
        assertEquals(3, s.count)
    }

    @Test
    fun `min and max track extremes`() {
        val s = RunningStats()
        listOf(5.0, 1.0, 9.0, 3.0).forEach { s.add(it) }
        assertEquals(1.0, s.minimum(), 1e-9)
        assertEquals(9.0, s.maximum(), 1e-9)
    }

    @Test
    fun `capacity evicts the oldest sample`() {
        val s = RunningStats(capacity = 3)
        listOf(1.0, 2.0, 3.0, 4.0).forEach { s.add(it) }
        assertEquals(3, s.count)
        assertEquals(3.0, s.average(), 1e-9) // average of 2 + 3 + 4
    }

    @Test
    fun `negative and nan samples are ignored`() {
        val s = RunningStats()
        s.add(-5.0); s.add(Double.NaN); s.add(10.0)
        assertEquals(1, s.count)
        assertEquals(10.0, s.average(), 1e-9)
    }

    @Test
    fun `percentile p95 picks the near-maximum`() {
        val s = RunningStats(capacity = 100)
        for (i in 1..100) s.add(i.toDouble())
        assertEquals(95.0, s.percentile(0.95), 1e-9)
        assertEquals(100.0, s.percentile(1.0), 1e-9)
        assertEquals(1.0, s.percentile(0.0) + 0.0, 1e-9) // ceil(0*100)-1 → index 0
    }

    @Test
    fun `fps conversions`() {
        val s = RunningStats()
        s.add(16.666)
        assertEquals(60, s.currentFps(16.666))
        assertEquals(60, s.averageFps())
        assertEquals(0, s.currentFps(0.0))

        val empty = RunningStats()
        assertEquals(0, empty.averageFps())
    }

    @Test
    fun `clear empties the window`() {
        val s = RunningStats()
        s.add(12.0)
        s.clear()
        assertEquals(0, s.count)
        assertEquals(0.0, s.average(), 1e-9)
    }

    @Test
    fun `aim session result derives accuracy and hits per second`() {
        val r = AimSessionResult(
            hits = 8, misses = 2, totalShots = 10, bestStreak = 5,
            averageReactionMs = 420.0, bestReactionMs = 300.0,
            score = 950, elapsedMs = 10_000
        )
        assertEquals(80.0, r.accuracy, 1e-9)
        assertEquals(0.8, r.hitsPerSecond, 1e-9)
        val empty = AimSessionResult(0, 0, 0, 0, 0.0, 0.0, 0, 0)
        assertEquals(0.0, empty.accuracy, 1e-9)
        assertEquals(0.0, empty.hitsPerSecond, 1e-9)
        assertTrue(r.score > 0)
    }
}
