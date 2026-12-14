package dev.kazzu.godpanel.data

import dev.kazzu.godpanel.core.InMemoryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {

    private val store = InMemoryStore()
    private val settings = SettingsRepository(store)

    @Test
    fun `defaults match the documented behaviour`() {
        assertFalse(settings.onboardingDone)
        assertTrue(settings.persistentNotification)
        assertTrue(settings.hapticsEnabled)
        assertTrue(settings.animationsEnabled)
        assertFalse(settings.dockLeft)
        assertFalse(settings.autoShowFps)
    }

    @Test
    fun `values persist through a fresh repository instance`() {
        settings.onboardingDone = true
        settings.hapticsEnabled = false
        settings.panelScale = 1.15f
        settings.fpsPosX = 0.5f

        val reloaded = SettingsRepository(store)
        assertTrue(reloaded.onboardingDone)
        assertFalse(reloaded.hapticsEnabled)
        assertEquals(1.15f, reloaded.panelScale, 1e-6f)
        assertEquals(0.5f, reloaded.fpsPosX, 1e-6f)
    }

    @Test
    fun `panel scale is clamped to the supported range`() {
        settings.panelScale = 9f
        assertEquals(1.25f, settings.panelScale, 1e-6f)
        settings.panelScale = 0.1f
        assertEquals(0.85f, settings.panelScale, 1e-6f)
    }

    @Test
    fun `position values are clamped to the valid range`() {
        settings.fpsPosX = 2f
        assertEquals(1f, settings.fpsPosX, 1e-6f)
        settings.fpsPosY = -1f
        assertEquals(0f, settings.fpsPosY, 1e-6f)
    }

    @Test
    fun `reset all restores defaults`() {
        settings.onboardingDone = true
        settings.hapticsEnabled = false
        settings.autoShowFps = true
        settings.resetAll()
        assertFalse(settings.onboardingDone)
        assertTrue(settings.hapticsEnabled)
        assertFalse(settings.autoShowFps)
    }
}
