package dev.kazzu.godpanel.data

import dev.kazzu.godpanel.core.KeyValueStore

/**
 * Central application settings. Every entry is persisted through
 * [KeyValueStore] so behaviour survives restarts and is shared with the
 * overlay service (same process).
 */
class SettingsRepository(private val store: KeyValueStore) {

    /** Show the onboarding flow on next launch (reset from Settings). */
    var onboardingDone: Boolean
        get() = store.getBoolean(KEY_ONBOARDING, false)
        set(value) = store.putBoolean(KEY_ONBOARDING, value)

    /** Keep the persistent notification while the overlay service runs. */
    var persistentNotification: Boolean
        get() = store.getBoolean(KEY_NOTIFICATION, true)
        set(value) = store.putBoolean(KEY_NOTIFICATION, value)

    /** Haptic feedback for taps in the panel and aim trainer. */
    var hapticsEnabled: Boolean
        get() = store.getBoolean(KEY_HAPTICS, true)
        set(value) = store.putBoolean(KEY_HAPTICS, value)

    /** Animate panel expand/collapse and screen transitions. */
    var animationsEnabled: Boolean
        get() = store.getBoolean(KEY_ANIMATIONS, true)
        set(value) = store.putBoolean(KEY_ANIMATIONS, value)

    /** Dock the floating bubble to the left edge when the panel closes. */
    var dockLeft: Boolean
        get() = store.getBoolean(KEY_DOCK_LEFT, false)
        set(value) = store.putBoolean(KEY_DOCK_LEFT, value)

    /** Show the FPS chip automatically when the overlay service starts. */
    var autoShowFps: Boolean
        get() = store.getBoolean(KEY_AUTO_FPS, false)
        set(value) = store.putBoolean(KEY_AUTO_FPS, value)

    /** Last FPS chip position (normalised 0..1 of screen width). */
    var fpsPosX: Float
        get() = store.getFloat(KEY_FPS_X, 0.05f)
        set(value) = store.putFloat(KEY_FPS_X, value.coerceIn(0f, 1f))

    var fpsPosY: Float
        get() = store.getFloat(KEY_FPS_Y, 0.12f)
        set(value) = store.putFloat(KEY_FPS_Y, value.coerceIn(0f, 1f))

    /** Last crosshair overlay position offset in dp. */
    var crosshairOffsetX: Float
        get() = store.getFloat(KEY_CH_X, 0f)
        set(value) = store.putFloat(KEY_CH_X, value)

    var crosshairOffsetY: Float
        get() = store.getFloat(KEY_CH_Y, 0f)
        set(value) = store.putFloat(KEY_CH_Y, value)

    /** Touch test: show the raw latency number in milliseconds. */
    var touchTestShowRaw: Boolean
        get() = store.getBoolean(KEY_TOUCH_RAW, true)
        set(value) = store.putBoolean(KEY_TOUCH_RAW, value)

    /** Global UI scale multiplier for the floating panel (0.85 … 1.25). */
    var panelScale: Float
        get() = store.getFloat(KEY_PANEL_SCALE, 1f).coerceIn(0.85f, 1.25f)
        set(value) = store.putFloat(KEY_PANEL_SCALE, value.coerceIn(0.85f, 1.25f))

    /** Best aim-training score of the current device. */
    var aimBestScore: Int
        get() = store.getInt(KEY_AIM_BEST, 0)
        set(value) = store.putInt(KEY_AIM_BEST, value)

    /** Floating bubble position (normalised 0..1 of screen width/height). */
    var bubblePosX: Float
        get() = store.getFloat(KEY_BUBBLE_X, -1f)
        set(value) = store.putFloat(KEY_BUBBLE_X, value.coerceIn(0f, 1f))

    var bubblePosY: Float
        get() = store.getFloat(KEY_BUBBLE_Y, -1f)
        set(value) = store.putFloat(KEY_BUBBLE_Y, value.coerceIn(0f, 1f))

    /** Overlay widget visibility flags (persisted across service restarts). */
    var fpsOverlayVisible: Boolean
        get() = store.getBoolean(KEY_FPS_VISIBLE, false)
        set(value) = store.putBoolean(KEY_FPS_VISIBLE, value)

    var hzOverlayVisible: Boolean
        get() = store.getBoolean(KEY_HZ_VISIBLE, false)
        set(value) = store.putBoolean(KEY_HZ_VISIBLE, value)

    var crosshairOverlayVisible: Boolean
        get() = store.getBoolean(KEY_CH_VISIBLE, false)
        set(value) = store.putBoolean(KEY_CH_VISIBLE, value)

    /** Wipe every stored preference (Settings → reset). */
    fun resetAll() {
        store.remove(KEY_ONBOARDING)
        store.remove(KEY_NOTIFICATION)
        store.remove(KEY_HAPTICS)
        store.remove(KEY_ANIMATIONS)
        store.remove(KEY_DOCK_LEFT)
        store.remove(KEY_AUTO_FPS)
        store.remove(KEY_FPS_X)
        store.remove(KEY_FPS_Y)
        store.remove(KEY_CH_X)
        store.remove(KEY_CH_Y)
        store.remove(KEY_TOUCH_RAW)
        store.remove(KEY_PANEL_SCALE)
        store.remove(KEY_AIM_BEST)
        store.remove(KEY_BUBBLE_X)
        store.remove(KEY_BUBBLE_Y)
        store.remove(KEY_FPS_VISIBLE)
        store.remove(KEY_HZ_VISIBLE)
        store.remove(KEY_CH_VISIBLE)
    }

    companion object {
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_NOTIFICATION = "persistent_notification"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_DOCK_LEFT = "dock_left"
        private const val KEY_AUTO_FPS = "auto_show_fps"
        private const val KEY_FPS_X = "fps_pos_x"
        private const val KEY_FPS_Y = "fps_pos_y"
        private const val KEY_CH_X = "crosshair_offset_x"
        private const val KEY_CH_Y = "crosshair_offset_y"
        private const val KEY_TOUCH_RAW = "touch_test_show_raw"
        private const val KEY_PANEL_SCALE = "panel_scale"
        private const val KEY_AIM_BEST = "aim_best_score"
        private const val KEY_BUBBLE_X = "bubble_pos_x"
        private const val KEY_BUBBLE_Y = "bubble_pos_y"
        private const val KEY_FPS_VISIBLE = "fps_overlay_visible"
        private const val KEY_HZ_VISIBLE = "hz_overlay_visible"
        private const val KEY_CH_VISIBLE = "crosshair_overlay_visible"
    }
}
