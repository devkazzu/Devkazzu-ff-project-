package dev.kazzu.godpanel.ui.modules

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.DpiCalculator
import dev.kazzu.godpanel.databinding.FragmentDpiBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale

/**
 * Dual-mode DPI calculator:
 *  - Mouse mode: eDPI, cm/360, degrees-per-cm and inverse sensitivity for a
 *    target travel distance, with quick DPI presets.
 *  - Screen mode: physical panel DPI, density bucket and dp → px conversion.
 * Every field recalculates live through [DpiCalculator].
 */
class DpiFragment : Fragment(), Destination {

    private var _binding: FragmentDpiBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDpiBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = binding

        // Defaults reflect a typical competitive setup.
        b.inputDpi.setText("800")
        b.inputSens.setText("1.0")
        b.inputYaw.setText("0.022")
        b.inputTargetCm.setText("30")
        b.inputResW.setText("1080")
        b.inputResH.setText("2400")
        b.inputDiagonal.setText("6.7")
        b.inputWidthDp.setText("412")

        b.modeGroup.check(R.id.tabMouse)
        b.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mouse = checkedId == R.id.tabMouse
            b.mousePanel.visibility = if (mouse) View.VISIBLE else View.GONE
            b.screenPanel.visibility = if (mouse) View.GONE else View.VISIBLE
        }

        // Quick DPI presets write into the DPI field.
        mapOf(
            R.id.chip400 to "400", R.id.chip800 to "800",
            R.id.chip1600 to "1600", R.id.chip3200 to "3200"
        ).forEach { (chipId, value) ->
            b.root.findViewById<com.google.android.material.chip.Chip>(chipId)
                .setOnClickListener {
                    b.inputDpi.setText(value)
                    recalculateMouse()
                }
        }

        val mouseWatcher = simpleWatcher { recalculateMouse() }
        listOf(b.inputDpi, b.inputSens, b.inputYaw, b.inputTargetCm)
            .forEach { it.addTextChangedListener(mouseWatcher) }

        val screenWatcher = simpleWatcher { recalculateScreen() }
        listOf(b.inputResW, b.inputResH, b.inputDiagonal, b.inputWidthDp)
            .forEach { it.addTextChangedListener(screenWatcher) }

        recalculateMouse()
        recalculateScreen()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_dpi)

    private fun recalculateMouse() {
        val b = _binding ?: return
        val dpi = b.inputDpi.text?.toString()?.toIntOrNull()
        val sens = b.inputSens.text?.toString()?.toDoubleOrNull()
        val yaw = b.inputYaw.text?.toString()?.toDoubleOrNull()
            ?: DpiCalculator.DEFAULT_YAW
        val targetCm = b.inputTargetCm.text?.toString()?.toDoubleOrNull()

        if (dpi == null || sens == null || dpi <= 0 || sens <= 0 || yaw <= 0) {
            b.outEdpi.text = label(R.string.dpi_output_edpi, getString(R.string.dpi_invalid))
            b.outCm360.text = label(R.string.dpi_output_cm360, "—")
            b.outDegPerCm.text = label(R.string.dpi_output_deg_cm, "—")
            b.outTargetSens.text = label(R.string.dpi_result_sens, "—")
            return
        }

        b.outEdpi.text = label(
            R.string.dpi_output_edpi,
            String.format(Locale.US, "%.1f", DpiCalculator.eDpi(dpi, sens))
        )
        b.outCm360.text = label(
            R.string.dpi_output_cm360,
            String.format(Locale.US, "%.2f cm", DpiCalculator.cmPer360(dpi, sens, yaw))
        )
        b.outDegPerCm.text = label(
            R.string.dpi_output_deg_cm,
            String.format(
                Locale.US, "%.2f°",
                DpiCalculator.degreesFor(1.0, dpi, sens, yaw)
            )
        )
        b.outTargetSens.text = if (targetCm != null && targetCm > 0) {
            label(
                R.string.dpi_result_sens,
                String.format(
                    Locale.US, "%.3f",
                    DpiCalculator.sensitivityFromCm360(targetCm, dpi, yaw)
                )
            )
        } else {
            label(R.string.dpi_result_sens, "—")
        }
    }

    private fun recalculateScreen() {
        val b = _binding ?: return
        val w = b.inputResW.text?.toString()?.toIntOrNull()
        val h = b.inputResH.text?.toString()?.toIntOrNull()
        val diagonal = b.inputDiagonal.text?.toString()?.toDoubleOrNull()
        val widthDp = b.inputWidthDp.text?.toString()?.toIntOrNull()

        b.outPhysicalDpi.text = if (w != null && h != null && diagonal != null &&
            w > 0 && h > 0 && diagonal > 0
        ) {
            label(
                R.string.dpi_output_phys,
                String.format(
                    Locale.US, "%.1f ppi",
                    DpiCalculator.physicalDpi(w, h, diagonal)
                )
            )
        } else {
            label(R.string.dpi_output_phys, "—")
        }

        if (w != null && widthDp != null && widthDp > 0 && w > 0) {
            val dpi = DpiCalculator.densityDpi(w, widthDp)
            b.outDensityBucket.text = label(
                R.string.dpi_output_density,
                String.format(Locale.US, "%.0f dpi (%s)", dpi, densityBucket(dpi))
            )
            b.outDpToPx.text = label(
                R.string.dpi_output_px_dp,
                String.format(
                    Locale.US, "%.0f dp → %.0f px",
                    widthDp.toDouble(), DpiCalculator.dpToPx(widthDp.toFloat(), dpi.toInt()).toDouble()
                )
            )
        } else {
            b.outDensityBucket.text = label(R.string.dpi_output_density, "—")
            b.outDpToPx.text = label(R.string.dpi_output_px_dp, "—")
        }
    }

    private fun densityBucket(dpi: Double): String = when {
        dpi < 140 -> "ldpi"
        dpi < 180 -> "mdpi"
        dpi < 240 -> "hdpi"
        dpi < 320 -> "xhdpi"
        dpi < 480 -> "xxhdpi"
        else -> "xxxhdpi"
    }

    private fun label(res: Int, value: String): String =
        getString(res) + ": " + value

    private fun simpleWatcher(onChange: () -> Unit): TextWatcher =
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = onChange()
        }
}
