package dev.kazzu.godpanel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DpiCalculatorTest {

    @Test
    fun `edpi multiplies dpi by sensitivity`() {
        assertEquals(800.0, DpiCalculator.eDpi(800, 1.0), 1e-9)
        assertEquals(1600.0, DpiCalculator.eDpi(400, 4.0), 1e-9)
        assertEquals(2800.0, DpiCalculator.eDpi(800, 3.5), 1e-9)
    }

    @Test
    fun `cm per 360 matches the cs model`() {
        // dpi 800, sens 1.0, yaw 0.022:
        // counts = 360 / (0.022 * 1) = 16363.636…
        // inches = 16363.636 / 800 = 20.4545…
        // cm     = 20.4545 * 2.54 = 51.9545…
        val cm = DpiCalculator.cmPer360(800, 1.0)
        assertEquals(51.95, cm, 0.01)
    }

    @Test
    fun `sensitivity from cm per 360 inverts cm per 360`() {
        val original = 2.35
        val cm = DpiCalculator.cmPer360(1600, original)
        val restored = DpiCalculator.sensitivityFromCm360(cm, 1600)
        assertEquals(original, restored, 1e-9)
    }

    @Test
    fun `higher sensitivity reduces travel distance`() {
        val low = DpiCalculator.cmPer360(800, 1.0)
        val high = DpiCalculator.cmPer360(800, 4.0)
        assertTrue(high < low)
        assertEquals(low / 4.0, high, 1e-9)
    }

    @Test
    fun `degrees for distance is linear`() {
        val one = DpiCalculator.degreesFor(10.0, 800, 2.0)
        val two = DpiCalculator.degreesFor(20.0, 800, 2.0)
        assertEquals(one * 2, two, 1e-9)
    }

    @Test
    fun `physical dpi uses the diagonal`() {
        // 1920x1080 on a 24" panel ≈ 91.79 dpi
        val dpi = DpiCalculator.physicalDpi(1920, 1080, 24.0)
        assertEquals(91.79, dpi, 0.05)
    }

    @Test
    fun `density dpi from px and dp`() {
        assertEquals(320.0, DpiCalculator.densityDpi(640, 320), 1e-9)
        assertEquals(160.0, DpiCalculator.densityDpi(160, 160), 1e-9)
    }

    @Test
    fun `percent change rounds to one decimal`() {
        assertEquals(50.0, DpiCalculator.percentChange(200.0, 300.0), 1e-9)
        assertEquals(-25.0, DpiCalculator.percentChange(200.0, 150.0), 1e-9)
    }

    @Test
    fun `nearest standard dpi picks the closest step`() {
        assertEquals(800, DpiCalculator.nearestStandardDpi(780))
        assertEquals(400, DpiCalculator.nearestStandardDpi(350))
        assertEquals(1600, DpiCalculator.nearestStandardDpi(1550))
    }

    @Test
    fun `round sensitivity truncates to three decimals`() {
        // Truncation keeps display values stable: 2.3549 → 2.354.
        assertEquals(2.354, DpiCalculator.roundSensitivity(2.3549), 1e-9)
        assertTrue(abs(DpiCalculator.roundSensitivity(1.0009) - 1.0) < 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid dpi is rejected`() {
        DpiCalculator.cmPer360(0, 1.0)
    }
}
