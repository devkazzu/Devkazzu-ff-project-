package dev.kazzu.godpanel.ui.modules

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.CrosshairConfig
import dev.kazzu.godpanel.databinding.FragmentCrosshairBinding
import dev.kazzu.godpanel.overlay.OverlayService
import dev.kazzu.godpanel.ui.Destination

/**
 * Crosshair Studio: live preview, presets, full parameter control and
 * persistence through [CrosshairRepository][dev.kazzu.godpanel.data.CrosshairRepository].
 * The saved configuration drives the floating crosshair overlay.
 */
class CrosshairFragment : Fragment(), Destination {

    private var _binding: FragmentCrosshairBinding? = null
    private val binding get() = _binding!!

    private var config: CrosshairConfig = CrosshairConfig()
    private var updatingUi = false

    private val colorSwatches = linkedMapOf(
        0xFF00E676.toInt() to "Green",
        0xFFFF2740.toInt() to "Red",
        0xFFFFFFFF.toInt() to "White",
        0xFF00E5FF.toInt() to "Cyan",
        0xFFFFEB3B.toInt() to "Yellow",
        0xFFFF4081.toInt() to "Magenta"
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCrosshairBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        config = DevkazzuApp.container().crosshair.load()

        buildPresetChips()
        buildColorChips()
        bindControls()
        pushConfigToUi()
        updateOverlayButton()

        binding.saveButton.setOnClickListener {
            DevkazzuApp.container().crosshair.save(config)
            Toast.makeText(requireContext(), R.string.crosshair_saved, Toast.LENGTH_SHORT).show()
            OverlayService.pushOverlayConfig(requireContext())
        }
        binding.overlayButton.setOnClickListener { toggleOverlay() }
    }

    override fun onResume() {
        super.onResume()
        updateOverlayButton()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_crosshair)

    private fun buildPresetChips() {
        val group = binding.presetGroup
        group.removeAllViews()
        CrosshairConfig.presets().forEach { (name, preset) ->
            val chip = Chip(requireContext()).apply {
                text = name
                isCheckable = true
                setOnClickListener {
                    config = preset
                    pushConfigToUi()
                }
            }
            group.addView(chip)
        }
    }

    private fun buildColorChips() {
        val group = binding.colorGroup
        group.removeAllViews()
        colorSwatches.forEach { (color, name) ->
            val chip = Chip(requireContext()).apply {
                text = name
                isCheckable = true
                chipBackgroundColor = android.content.res.ColorStateList.valueOf(
                    if (config.color == color) {
                        requireContext().getColor(R.color.dk_surface_high)
                    } else {
                        requireContext().getColor(R.color.dk_surface)
                    }
                )
                setTextColor(
                    if (color == 0xFFFFFFFF.toInt()) 0xFF000000.toInt() else color
                )
                setOnClickListener {
                    config = config.copy(color = color)
                    pushConfigToUi()
                }
            }
            group.addView(chip)
        }
    }

    private fun bindControls() {
        val b = binding

        b.styleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || updatingUi) return@addOnButtonCheckedListener
            config = config.copy(
                style = when (checkedId) {
                    R.id.styleCircle -> CrosshairConfig.Style.CIRCLE
                    R.id.styleDot -> CrosshairConfig.Style.DOT
                    R.id.styleT -> CrosshairConfig.Style.T_SHAPE
                    else -> CrosshairConfig.Style.CROSS
                }
            )
            applyPreview()
        }

        b.sliderLength.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingUi) {
                config = config.copy(armLength = value); applyPreview()
            }
        }
        b.sliderGap.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingUi) {
                config = config.copy(gap = value); applyPreview()
            }
        }
        b.sliderThickness.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingUi) {
                config = config.copy(thickness = value); applyPreview()
            }
        }
        b.sliderOpacity.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingUi) {
                config = config.copy(opacity = value.toInt()); applyPreview()
            }
        }
        b.sliderOffsetX.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingUi) {
                config = config.copy(offsetX = value); applyPreview()
            }
        }
        b.sliderOffsetY.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingUi) {
                config = config.copy(offsetY = value); applyPreview()
            }
        }

        b.switchDot.setOnCheckedChangeListener { _, checked ->
            if (!updatingUi) { config = config.copy(dot = checked); applyPreview() }
        }
        b.switchOutline.setOnCheckedChangeListener { _, checked ->
            if (!updatingUi) { config = config.copy(outline = checked); applyPreview() }
        }
    }

    private fun pushConfigToUi() {
        val b = _binding ?: return
        updatingUi = true

        when (config.style) {
            CrosshairConfig.Style.CROSS -> b.styleGroup.check(R.id.styleCross)
            CrosshairConfig.Style.CIRCLE -> b.styleGroup.check(R.id.styleCircle)
            CrosshairConfig.Style.DOT -> b.styleGroup.check(R.id.styleDot)
            CrosshairConfig.Style.T_SHAPE -> b.styleGroup.check(R.id.styleT)
        }
        b.sliderLength.value = config.armLength.coerceIn(2f, 40f)
        b.sliderGap.value = config.gap.coerceIn(0f, 30f)
        b.sliderThickness.value = config.thickness.coerceIn(1f, 12f)
        b.sliderOpacity.value = config.opacity.coerceIn(10, 100).toFloat()
        b.sliderOffsetX.value = config.offsetX.coerceIn(-60f, 60f)
        b.sliderOffsetY.value = config.offsetY.coerceIn(-60f, 60f)
        b.switchDot.isChecked = config.dot
        b.switchOutline.isChecked = config.outline

        // Highlight the active colour chip.
        for (i in 0 until b.colorGroup.childCount) {
            val chip = b.colorGroup.getChildAt(i) as? Chip ?: continue
            val color = colorSwatches.entries.firstOrNull { it.value == chip.text.toString() }?.key
            chip.isChecked = color == config.color
        }

        updatingUi = false
        applyPreview()
    }

    private fun applyPreview() {
        _binding?.previewView?.config = config
    }

    private fun toggleOverlay() {
        val context = requireContext()
        if (OverlayService.isCrosshairVisible()) {
            OverlayService.setCrosshairVisible(context, false)
            Toast.makeText(context, R.string.crosshair_hide_overlay, Toast.LENGTH_SHORT).show()
        } else {
            if (!android.provider.Settings.canDrawOverlays(context)) {
                Toast.makeText(context, R.string.crosshair_overlay_blocked, Toast.LENGTH_SHORT).show()
                (activity as? dev.kazzu.godpanel.ui.MainActivity)?.openPermissionScreen()
                return
            }
            DevkazzuApp.container().crosshair.save(config)
            OverlayService.setCrosshairVisible(context, true)
            Toast.makeText(context, R.string.crosshair_overlay_started, Toast.LENGTH_SHORT).show()
        }
        binding.root.postDelayed({ if (isAdded) updateOverlayButton() }, 400)
    }

    private fun updateOverlayButton() {
        val b = _binding ?: return
        b.overlayButton.setText(
            if (OverlayService.isCrosshairVisible()) R.string.crosshair_hide_overlay
            else R.string.crosshair_show_overlay
        )
    }
}
