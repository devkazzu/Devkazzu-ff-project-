package dev.kazzu.godpanel.ui.modules

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.FpsMeter
import dev.kazzu.godpanel.databinding.FragmentFpsBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale

/**
 * FPS information screen: live Choreographer-based meter with average,
 * min/max frame rate, frame time, P95 and a rolling sparkline.
 */
class FpsFragment : Fragment(), Destination {

    private var _binding: FragmentFpsBinding? = null
    private val binding get() = _binding!!

    private val meter = FpsMeter()
    private var minFps = Int.MAX_VALUE
    private var maxFps = 0
    private var lastFrameMs = 0.0

    private val listener = FpsMeter.Listener { frameTimeMs, _, averageFps ->
        val b = _binding ?: return@Listener
        lastFrameMs = frameTimeMs
        minFps = minOf(minFps, averageFps)
        maxFps = maxOf(maxFps, (1000.0 / frameTimeMs).toInt())

        b.fpsValue.text = averageFps.toString()
        b.valueAvg.text = averageFps.toString()
        b.valueMin.text = if (minFps == Int.MAX_VALUE) "—" else minFps.toString()
        b.valueMax.text = if (maxFps == 0) "—" else maxFps.toString()
        b.valueFrameTime.text = String.format(Locale.US, "%.1f ms", frameTimeMs)
        b.valueP95.text = String.format(
            Locale.US, "%.1f ms", meter.frameStats.percentile(0.95)
        )
        b.sparkline.pushSample(frameTimeMs.toFloat())
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFpsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        meter.addListener(listener)
        binding.toggleButton.setOnClickListener { toggle() }
        binding.fpsValue.text = "—"
        binding.valueAvg.text = "—"
        binding.valueMin.text = "—"
        binding.valueMax.text = "—"
        binding.valueFrameTime.text = "—"
        binding.valueP95.text = "—"
    }

    override fun onStart() {
        super.onStart()
        // Meter only runs while the user is watching this screen.
        if (meter.running) renderRunningState(true)
    }

    override fun onStop() {
        super.onStop()
        if (meter.running) {
            meter.stop()
            renderRunningState(false)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        meter.stop()
        meter.removeListener(listener)
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_fps)

    private fun toggle() {
        if (meter.running) {
            meter.stop()
            renderRunningState(false)
        } else {
            minFps = Int.MAX_VALUE
            maxFps = 0
            binding.sparkline.clear()
            meter.start()
            renderRunningState(true)
        }
    }

    private fun renderRunningState(running: Boolean) {
        val b = _binding ?: return
        b.fpsLabel.setText(if (running) R.string.fps_running else R.string.fps_stopped)
        b.toggleButton.setText(if (running) R.string.fps_stop else R.string.fps_start)
    }
}
