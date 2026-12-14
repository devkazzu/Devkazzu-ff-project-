package dev.kazzu.godpanel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrosshairConfigTest {

    @Test
    fun `default config is valid`() {
        val c = CrosshairConfig()
        assertEquals(CrosshairConfig.Style.CROSS, c.style)
        assertEquals(100, c.opacity)
        assertTrue(c.resolvedColor() ushr 24 in 1u..255u)
    }

    @Test
    fun `opacity multiplies the alpha channel`() {
        val c = CrosshairConfig(color = 0xFFFF0000.toInt(), opacity = 50)
        val resolved = c.resolvedColor()
        val alpha = (resolved ushr 24) and 0xFF
        assertEquals(127, alpha) // 255 * 50 / 100
        assertEquals(0xFFFF0000.toInt() and 0x00FFFFFF, resolved and 0x00FFFFFF)
    }

    @Test
    fun `clamped is an identity for a config built at the boundaries`() {
        val boundary = CrosshairConfig(
            armLength = CrosshairConfig.MAX_ARM,
            gap = CrosshairConfig.MAX_GAP,
            thickness = CrosshairConfig.MAX_THICKNESS,
            opacity = 0,
            offsetX = CrosshairConfig.MAX_OFFSET,
            offsetY = -CrosshairConfig.MAX_OFFSET
        )
        assertEquals(boundary, boundary.clamped())
    }

    @Test
    fun `clamped normalises style-independent rounding`() {
        val c = CrosshairConfig(
            armLength = 12.749f, gap = 5.2f, thickness = 3.5f,
            opacity = 90, offsetX = -12.5f, offsetY = 8.25f
        )
        val clamped = c.clamped()
        assertEquals(c.armLength, clamped.armLength, 0f)
        assertEquals(c.opacity, clamped.opacity)
        assertEquals(0f, (clamped.offsetX - c.offsetX), 0f)
    }

    @Test
    fun `presets construct without throwing`() {
        val presets = CrosshairConfig.presets()
        assertTrue(presets.size >= 4)
        presets.forEach { (name, config) ->
            assertTrue(name.isNotBlank())
            // Round-trip through clamped must be a no-op for presets.
            assertEquals(config, config.clamped())
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `constructor rejects out of range opacity`() {
        CrosshairConfig(opacity = 101)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `constructor rejects negative thickness`() {
        CrosshairConfig(thickness = -1f)
    }
}
