package dev.kazzu.godpanel

import android.content.Context
import dev.kazzu.godpanel.core.KeyValueStore
import dev.kazzu.godpanel.core.SharedPrefsStore
import dev.kazzu.godpanel.core.ThemeManager
import dev.kazzu.godpanel.data.CrosshairRepository
import dev.kazzu.godpanel.data.SensitivityRepository
import dev.kazzu.godpanel.data.SettingsRepository

/**
 * Tiny manual dependency container (no reflection, no frameworks).
 * One instance lives on [DevkazzuApp] and is shared by activities and the
 * overlay service within the same process.
 */
class AppContainer(context: Context) {

    val store: KeyValueStore = SharedPrefsStore(
        context.applicationContext.getSharedPreferences("devkazzu.prefs", Context.MODE_PRIVATE)
    )

    val settings: SettingsRepository = SettingsRepository(store)
    val sensitivity: SensitivityRepository = SensitivityRepository(store)
    val crosshair: CrosshairRepository = CrosshairRepository(store)
    val themeManager: ThemeManager = ThemeManager(context)
}
