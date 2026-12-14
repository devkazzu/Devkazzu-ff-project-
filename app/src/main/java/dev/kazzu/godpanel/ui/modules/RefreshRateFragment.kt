package dev.kazzu.godpanel.ui.modules

import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.RefreshRateInfo
import dev.kazzu.godpanel.databinding.FragmentRefreshRateBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale

/**
 * Refresh rate information: current rate (kept live through a
 * [DisplayManager.DisplayListener]), every supported display mode, display
 * metrics and an interactive smoothness test animation.
 */
class RefreshRateFragment : Fragment(), Destination {

    private var _binding: FragmentRefreshRateBinding? = null
    private val binding get() = _binding!!

    private var displayManager: DisplayManager? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (isAdded) render()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRefreshRateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        displayManager = requireContext()
            .getSystemService(android.content.Context.DISPLAY_SERVICE) as DisplayManager
        displayManager?.registerDisplayListener(displayListener, null)

        binding.testButton.setOnClickListener {
            if (binding.smoothnessView.isRunning) {
                binding.smoothnessView.stop()
                binding.testButton.setText(R.string.refresh_test)
            } else {
                binding.smoothnessView.start()
                binding.testButton.setText(R.string.refresh_test_stop)
            }
        }
        render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        displayManager?.unregisterDisplayListener(displayListener)
        binding.smoothnessView.stop()
        displayManager = null
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_refresh)

    private fun render() {
        val b = _binding ?: return
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return

        val hz = RefreshRateInfo.currentHz(display)
        b.refreshValue.text = getString(R.string.refresh_hz_value, hz)

        // Supported modes
        b.modesContainer.removeAllViews()
        val modes = RefreshRateInfo.supportedModes(display)
        modes.forEach { mode ->
            val row = TextView(requireContext())
            row.text = getString(R.string.refresh_mode_line, mode.width, mode.height, mode.refreshRateHz) +
                if (mode.preferred) "  ·  " + getString(R.string.refresh_preferred) else ""
            row.setTextColor(
                if (mode.preferred) {
                    androidx.core.content.ContextCompat.getColor(requireContext(), R.color.dk_red_bright)
                } else {
                    androidx.core.content.ContextCompat.getColor(requireContext(), R.color.dk_text_primary)
                }
            )
            row.textSize = 14f
            row.setPadding(0, 8, 0, 8)
            b.modesContainer.addView(row)
        }

        // Display metrics
        val metrics = resources.displayMetrics
        val size = android.graphics.Point().also {
            @Suppress("DEPRECATION")
            display.getRealSize(it)
        }
        b.displayInfo.text = String.format(
            Locale.US,
            "%s · %d × %d px · %d dpi density · %s",
            display.name?.toString() ?: "Display 0",
            size.x, size.y, metrics.densityDpi,
            getString(R.string.refresh_density) + " " + metrics.densityDpi
        )
    }
}
