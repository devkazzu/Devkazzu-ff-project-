package dev.kazzu.godpanel.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.databinding.ActivityPermissionBinding
import dev.kazzu.godpanel.overlay.OverlayService

/**
 * Overlay permission onboarding: explains why the permission is needed,
 * reflects the live grant status, deep-links into the system settings page
 * and can start the overlay service immediately once granted.
 */
class PermissionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionBinding

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(DevkazzuApp.container().themeManager.currentTheme())
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.openSettingsButton.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            overlaySettingsLauncher.launch(intent)
        }
        binding.startNowButton.setOnClickListener { startOverlay() }
        binding.continueButton.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        renderStatus()
    }

    private val overlaySettingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    private fun renderStatus() {
        val granted = Settings.canDrawOverlays(this)
        binding.statusText.setText(
            if (granted) R.string.permission_status_granted
            else R.string.permission_status_missing
        )
        binding.statusDot.setBackgroundColor(
            ContextCompat.getColor(
                this,
                if (granted) R.color.dk_success else R.color.dk_warning
            )
        )
        binding.startNowButton.isEnabled = granted
        binding.startNowButton.alpha = if (granted) 1f else 0.5f
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        OverlayService.start(this)
        finish()
    }
}
