package dev.kazzu.godpanel.ui.modules

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.AccentTheme
import dev.kazzu.godpanel.databinding.FragmentThemeBinding
import dev.kazzu.godpanel.ui.Destination

/**
 * Theme customization: accent colour (recreates the activity with the new
 * theme), glass intensity, animation preference and floating panel scale.
 */
class ThemeFragment : Fragment(), Destination {

    private var _binding: FragmentThemeBinding? = null
    private val binding get() = _binding!!

    private var suppressCallbacks = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentThemeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val themeManager = DevkazzuApp.container().themeManager
        val settings = DevkazzuApp.container().settings

        buildAccentRow(themeManager.accent) { selected ->
            themeManager.accent = selected
            themeManager.applyAccent()
            // Recreate so every screen picks up the new theme resources.
            activity?.recreate()
        }

        suppressCallbacks = true
        binding.sliderGlass.value = themeManager.glassIntensity.toFloat()
        binding.switchAnimations.isChecked = settings.animationsEnabled
        binding.sliderPanelScale.value = settings.panelScale
        suppressCallbacks = false

        binding.sliderGlass.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !suppressCallbacks) {
                themeManager.glassIntensity = value.toInt()
            }
        }
        binding.switchAnimations.setOnCheckedChangeListener { _, checked ->
            if (!suppressCallbacks) {
                settings.animationsEnabled = checked
                themeManager.animationsEnabled = checked
            }
        }
        binding.sliderPanelScale.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !suppressCallbacks) {
                settings.panelScale = value
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_theme)

    private fun buildAccentRow(current: AccentTheme, onSelected: (AccentTheme) -> Unit) {
        val row = binding.accentRow
        row.removeAllViews()
        val size = resources.getDimensionPixelSize(R.dimen.accent_swatch_size)
        val margin = resources.getDimensionPixelSize(R.dimen.accent_swatch_margin)

        AccentTheme.entries.forEach { accent ->
            val swatch = View(requireContext()).apply {
                setBackgroundColor(accent.color)
                contentDescription = accent.label
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginEnd = margin
                }
                elevation = if (accent == current) 8f else 2f
                alpha = if (accent == current) 1f else 0.65f
                setOnClickListener { onSelected(accent) }
            }
            // Selection ring
            val wrapper = FrameLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(size + margin / 2, size + margin / 2)
                background = if (accent == current) {
                    resources.getDrawable(R.drawable.bg_accent_selected, null)
                } else null
                addView(
                    swatch,
                    FrameLayout.LayoutParams(size, size).apply {
                        gravity = Gravity.CENTER
                    }
                )
            }
            row.addView(wrapper)
        }
    }
}
