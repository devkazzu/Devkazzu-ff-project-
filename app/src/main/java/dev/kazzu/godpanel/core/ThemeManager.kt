package dev.kazzu.godpanel.core

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.ColorInt
import dev.kazzu.godpanel.R

/**
 * Accent variants available in the Theme Customization module.
 * Each accent maps to a concrete theme overlay resource.
 */
enum class AccentTheme(val label: String, val themeRes: Int, @ColorInt val color: Int) {
    NEON_RED("Neon Red", R.style.Theme_DevkazzuGodPanel, 0xFFFF2740.toInt()),
    CRIMSON("Crimson", R.style.Theme_DevkazzuGodPanel_Crimson, 0xFFFF0033.toInt()),
    TOXIC_GREEN("Toxic Green", R.style.Theme_DevkazzuGodPanel_Green, 0xFF00E676.toInt()),
    CYAN_PULSE("Cyan Pulse", R.style.Theme_DevkazzuGodPanel_Cyan, 0xFF00E5FF.toInt()),
    VIOLET("Violet", R.style.Theme_DevkazzuGodPanel_Violet, 0xFFB14AFF.toInt())
}

/**
 * Persisted theme engine. Reads the selected accent + UI preferences and
 * exposes the theme resource that activities must install before inflation.
 *
 * All writes go through [SharedPreferences] so the choice survives restarts
 * and is readable by the floating overlay service in the same process.
 */
class ThemeManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var accent: AccentTheme
        get() {
            val name = prefs.getString(KEY_ACCENT, AccentTheme.NEON_RED.name)
            return AccentTheme.entries.firstOrNull { it.name == name } ?: AccentTheme.NEON_RED
        }
        set(value) {
            prefs.edit().putString(KEY_ACCENT, value.name).apply()
        }

    var animationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIMATIONS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()
        }

    var glassIntensity: Int
        get() = prefs.getInt(KEY_GLASS, 2).coerceIn(0, 3)
        set(value) {
            prefs.edit().putInt(KEY_GLASS, value.coerceIn(0, 3)).apply()
        }

    /** Theme resource an activity must call [android.app.Activity.setTheme] with. */
    fun currentTheme(): Int = accent.themeRes

    /** Called once at process start so later components can read the accent. */
    fun applyAccent() {
        activeAccent = accent
    }

    fun reset() {
        prefs.edit().remove(KEY_ACCENT).remove(KEY_ANIMATIONS).remove(KEY_GLASS).apply()
        applyAccent()
    }

    companion object {
        @Volatile
        var activeAccent: AccentTheme = AccentTheme.NEON_RED
            private set

        private const val PREFS = "devkazzu.theme"
        private const val KEY_ACCENT = "accent"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_GLASS = "glass_intensity"
    }
}
