package dev.kazzu.godpanel

import android.app.Application
import dev.kazzu.godpanel.core.ThemeManager

/**
 * Application entry point for DEVKAZZU GOD PANEL.
 *
 * Responsibilities:
 *  - initialize the persisted theme engine before any UI is created,
 *  - expose a single application-scoped [ThemeManager] instance.
 */
class DevkazzuApp : Application() {

    lateinit var container: AppContainer
        private set

    val themeManager: ThemeManager get() = container.themeManager

    override fun onCreate() {
        super.onCreate()
        instance = this
        container = AppContainer(this)
        container.themeManager.applyAccent()
    }

    companion object {
        @Volatile
        private var instance: DevkazzuApp? = null

        @JvmStatic
        fun get(): DevkazzuApp =
            instance ?: error("DevkazzuApp has not been created yet")

        @JvmStatic
        fun container(): AppContainer = get().container
    }
}
