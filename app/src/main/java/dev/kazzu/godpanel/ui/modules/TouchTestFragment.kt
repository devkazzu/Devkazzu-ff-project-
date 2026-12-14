package dev.kazzu.godpanel.ui.modules

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.TouchLatencyTracker
import dev.kazzu.godpanel.databinding.FragmentTouchTestBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale

/**
 * Touch Response Test: measures contact-to-frame latency with
 * [TouchLatencyTracker] and shows last/avg/min/max/p95 statistics.
 */
class TouchTestFragment : Fragment(), Destination {

    private var _binding: FragmentTouchTestBinding? = null
    private val binding get() = _binding!!

    private val tracker = TouchLatencyTracker()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTouchTestBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.touchArea.tracker = tracker
        binding.touchArea.onSample = { last, avg, samples ->
            if (isAdded) renderStats(last, avg, samples)
        }
        binding.resetButton.setOnClickListener { reset() }
        renderStats(0.0, 0.0, 0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        tracker.reset()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_touch)

    private fun reset() {
        tracker.reset()
        binding.touchArea.reset()
        renderStats(0.0, 0.0, 0)
    }

    private fun renderStats(last: Double, average: Double, samples: Int) {
        val b = _binding ?: return
        val stats = tracker.stats

        b.valueLast.text = if (samples > 0) {
            getString(R.string.touch_ms_value, last.toFloat())
        } else getString(R.string.touch_none)

        b.valueAverage.text = if (samples > 0) {
            getString(R.string.touch_ms_value, average.toFloat())
        } else getString(R.string.touch_none)

        b.valueMin.text = if (samples > 0) {
            getString(R.string.touch_ms_value, stats.minimum().toFloat())
        } else getString(R.string.touch_none)

        b.valueMax.text = if (samples > 0) {
            getString(R.string.touch_ms_value, stats.maximum().toFloat())
        } else getString(R.string.touch_none)

        b.valueP95.text = if (samples > 0) {
            getString(R.string.touch_ms_value, stats.percentile(0.95).toFloat())
        } else getString(R.string.touch_none)

        b.sampleCount.text = String.format(Locale.US, "Samples: %d", samples)
    }
}
