package dev.kazzu.godpanel.data

import dev.kazzu.godpanel.core.CrosshairConfig
import dev.kazzu.godpanel.core.KeyValueStore
import org.json.JSONObject

/**
 * Persists the custom crosshair configuration used by both the preview
 * screen and the floating overlay.
 */
class CrosshairRepository(private val store: KeyValueStore) {

    fun load(): CrosshairConfig {
        val raw = store.getString(KEY, null) ?: return CrosshairConfig()
        return runCatching {
            val json = JSONObject(raw)
            CrosshairConfig(
                style = CrosshairConfig.Style.valueOf(
                    json.optString("style", CrosshairConfig.Style.CROSS.name)
                ),
                armLength = json.getDouble("armLength").toFloat(),
                gap = json.getDouble("gap").toFloat(),
                thickness = json.getDouble("thickness").toFloat(),
                dot = json.getBoolean("dot"),
                outline = json.getBoolean("outline"),
                color = json.getInt("color"),
                opacity = json.getInt("opacity"),
                offsetX = json.getDouble("offsetX").toFloat(),
                offsetY = json.getDouble("offsetY").toFloat()
            ).clamped()
        }.getOrDefault(CrosshairConfig())
    }

    fun save(config: CrosshairConfig) {
        val json = JSONObject().apply {
            put("style", config.style.name)
            put("armLength", config.armLength.toDouble())
            put("gap", config.gap.toDouble())
            put("thickness", config.thickness.toDouble())
            put("dot", config.dot)
            put("outline", config.outline)
            put("color", config.color)
            put("opacity", config.opacity)
            put("offsetX", config.offsetX.toDouble())
            put("offsetY", config.offsetY.toDouble())
        }
        store.putString(KEY, json.toString())
    }

    companion object {
        private const val KEY = "crosshair_config"
    }
}
