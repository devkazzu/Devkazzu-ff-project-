package dev.kazzu.godpanel.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/**
 * Overlay permission onboarding screen. Full implementation lands with the
 * overlay feature batch; the activity exists so the manifest entry resolves.
 */
class PermissionActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
