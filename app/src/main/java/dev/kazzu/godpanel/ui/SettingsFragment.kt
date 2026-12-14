package dev.kazzu.godpanel.ui

import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.databinding.FragmentSettingsBinding

/**
 * Application settings: overlay permission status, notification and
 * haptics preferences, animation and dock behaviour, plus data reset
 * actions. Every switch writes straight through [SettingsRepository].
 */
class SettingsFragment : Fragment(), Destination {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val settings get() = DevkazzuApp.container().settings
    private val themeManager get() = DevkazzuApp.container().themeManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = binding

        b.switchNotification.isChecked = settings.persistentNotification
        b.switchHaptics.isChecked = settings.hapticsEnabled
        b.switchAnimations.isChecked = settings.animationsEnabled
        b.switchAutofps.isChecked = settings.autoShowFps
        b.switchDockLeft.isChecked = settings.dockLeft

        b.switchNotification.setOnCheckedChangeListener { _, checked ->
            settings.persistentNotification = checked
            dev.kazzu.godpanel.overlay.OverlayService.refreshNotification(requireContext())
        }
        b.switchHaptics.setOnCheckedChangeListener { _, checked ->
            settings.hapticsEnabled = checked
        }
        b.switchAnimations.setOnCheckedChangeListener { _, checked ->
            settings.animationsEnabled = checked
            themeManager.animationsEnabled = checked
        }
        b.switchAutofps.setOnCheckedChangeListener { _, checked ->
            settings.autoShowFps = checked
        }
        b.switchDockLeft.setOnCheckedChangeListener { _, checked ->
            settings.dockLeft = checked
        }

        b.openPermissionButton.setOnClickListener {
            (activity as? MainActivity)?.openPermissionScreen()
        }

        b.resetOnboardingButton.setOnClickListener {
            settings.onboardingDone = false
            (activity as? MainActivity)?.showDashboard()
        }

        b.resetAllButton.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setMessage(R.string.settings_reset_confirm)
                .setPositiveButton(R.string.common_apply) { _, _ ->
                    settings.resetAll()
                    themeManager.reset()
                    android.widget.Toast.makeText(
                        requireContext(), R.string.settings_reset_done,
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    view.postDelayed({ if (isAdded) activity?.recreate() }, 300)
                }
                .setNegativeButton(R.string.common_close, null)
                .show()
        }

        val info = requireContext().packageManager.getPackageInfo(requireContext().packageName, 0)
        val versionCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
        b.versionText.text = getString(
            R.string.settings_about, info.versionName ?: "1.0.0", versionCode.toInt()
        )
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(requireContext())
        binding.permissionStatus.setText(
            if (granted) R.string.settings_permission_granted
            else R.string.settings_permission_missing
        )
        binding.permissionStatus.setTextColor(
            androidx.core.content.ContextCompat.getColor(
                requireContext(),
                if (granted) R.color.dk_success else R.color.dk_warning
            )
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_settings)
}
