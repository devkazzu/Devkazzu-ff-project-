package dev.kazzu.godpanel.data

import dev.kazzu.godpanel.core.KeyValueStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * A user-defined sensitivity preset for a specific game configuration.
 * Stored as JSON inside [KeyValueStore]; no framework dependency.
 */
data class SensitivityProfile(
    val id: String,
    val name: String,
    val game: String,
    val dpi: Int,
    val sensitivity: Double,
    /** Degrees per count at sensitivity 1.0 (0.022 for CS-style titles). */
    val yaw: Double = dev.kazzu.godpanel.core.DpiCalculator.DEFAULT_YAW,
    val adsSensitivity: Double = 1.0,
    val notes: String = "",
    val updatedAtMs: Long = 0L
) {
    fun eDpi(): Double = dev.kazzu.godpanel.core.DpiCalculator.eDpi(dpi, sensitivity)

    fun cmPer360(): Double =
        dev.kazzu.godpanel.core.DpiCalculator.cmPer360(dpi, sensitivity, yaw)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("game", game)
        put("dpi", dpi)
        put("sensitivity", sensitivity)
        put("yaw", yaw)
        put("adsSensitivity", adsSensitivity)
        put("notes", notes)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJson(json: JSONObject): SensitivityProfile = SensitivityProfile(
            id = json.getString("id"),
            name = json.getString("name"),
            game = json.optString("game"),
            dpi = json.getInt("dpi"),
            sensitivity = json.getDouble("sensitivity"),
            yaw = json.optDouble("yaw", dev.kazzu.godpanel.core.DpiCalculator.DEFAULT_YAW),
            adsSensitivity = json.optDouble("adsSensitivity", 1.0),
            notes = json.optString("notes"),
            updatedAtMs = json.optLong("updatedAtMs", 0L)
        )
    }
}

/**
 * CRUD repository for [SensitivityProfile]s backed by a JSON array in
 * [KeyValueStore]. Fully unit-testable through [dev.kazzu.godpanel.core.InMemoryStore].
 */
class SensitivityRepository(private val store: KeyValueStore) {

    fun getAll(): List<SensitivityProfile> {
        val raw = store.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { SensitivityProfile.fromJson(array.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun save(profile: SensitivityProfile): SensitivityProfile {
        val list = getAll().toMutableList()
        val stamped = if (profile.updatedAtMs > 0) profile
        else profile.copy(updatedAtMs = System.currentTimeMillis())
        val index = list.indexOfFirst { it.id == stamped.id }
        if (index >= 0) list[index] = stamped else list.add(stamped)
        persist(list)
        return stamped
    }

    fun delete(id: String) {
        persist(getAll().filterNot { it.id == id })
    }

    fun clear() {
        store.remove(KEY)
    }

    fun findById(id: String): SensitivityProfile? = getAll().firstOrNull { it.id == id }

    private fun persist(list: List<SensitivityProfile>) {
        val array = JSONArray()
        list.forEach { array.put(it.toJson()) }
        store.putString(KEY, array.toString())
    }

    companion object {
        private const val KEY = "sensitivity_profiles"
    }
}
