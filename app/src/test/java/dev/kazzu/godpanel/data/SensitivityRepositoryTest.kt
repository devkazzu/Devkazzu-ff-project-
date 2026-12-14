package dev.kazzu.godpanel.data

import dev.kazzu.godpanel.core.InMemoryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitivityRepositoryTest {

    private val store = InMemoryStore()
    private val repo = SensitivityRepository(store)

    private fun sample(id: String = "p1") = SensitivityProfile(
        id = id,
        name = "Rifler",
        game = "FPS Classic",
        dpi = 800,
        sensitivity = 2.35,
        yaw = 0.022,
        adsSensitivity = 0.9,
        notes = "main preset"
    )

    @Test
    fun `empty store returns no profiles`() {
        assertTrue(repo.getAll().isEmpty())
    }

    @Test
    fun `save and reload round-trips every field`() {
        repo.save(sample())
        val loaded = repo.getAll().single()
        // The stamp is assigned by save(); compare everything else exactly.
        assertEquals(sample().copy(updatedAtMs = loaded.updatedAtMs), loaded)
        assertTrue(loaded.updatedAtMs > 0)
    }

    @Test
    fun `saving the same id updates in place`() {
        repo.save(sample())
        repo.save(sample().copy(name = "AWPer", sensitivity = 1.1))
        val all = repo.getAll()
        assertEquals(1, all.size)
        assertEquals("AWPer", all.single().name)
        assertEquals(1.1, all.single().sensitivity, 1e-9)
    }

    @Test
    fun `multiple profiles are kept sorted by insertion`() {
        repo.save(sample("a"))
        repo.save(sample("b"))
        repo.save(sample("c"))
        assertEquals(listOf("a", "b", "c"), repo.getAll().map { it.id })
    }

    @Test
    fun `delete removes only the requested id`() {
        repo.save(sample("a"))
        repo.save(sample("b"))
        repo.delete("a")
        assertEquals(listOf("b"), repo.getAll().map { it.id })
        assertNull(repo.findById("a"))
    }

    @Test
    fun `clear wipes everything`() {
        repo.save(sample())
        repo.clear()
        assertTrue(repo.getAll().isEmpty())
    }

    @Test
    fun `corrupted json degrades to an empty list instead of crashing`() {
        store.putString("sensitivity_profiles", "{not-json")
        assertTrue(repo.getAll().isEmpty())
    }

    @Test
    fun `derived metrics use the dpi calculator`() {
        val p = SensitivityProfile(id = "x", name = "n", game = "g", dpi = 800, sensitivity = 1.0)
        assertEquals(800.0, p.eDpi(), 1e-9)
        assertEquals(51.95, p.cmPer360(), 0.01)
    }
}
