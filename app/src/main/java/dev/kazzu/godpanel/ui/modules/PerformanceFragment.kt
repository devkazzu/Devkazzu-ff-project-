package dev.kazzu.godpanel.ui.modules

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.DeviceStatsCollector
import dev.kazzu.godpanel.databinding.FragmentPerformanceBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale

/**
 * Gaming performance information: device identity, CPU (live frequencies),
 * RAM, GPU, battery and uptime. Refreshed once per second while visible.
 */
class PerformanceFragment : Fragment(), Destination {

    private var _binding: FragmentPerformanceBinding? = null
    private val binding get() = _binding!!

    private val handler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1_000)
        }
    }

    private var gpuInfo: DeviceStatsCollector.GpuInfo? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPerformanceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.refreshButton.setOnClickListener { render(forceGpu = true) }
        render(forceGpu = true)
    }

    override fun onStart() {
        super.onStart()
        handler.post(refreshRunnable)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(refreshRunnable)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        handler.removeCallbacks(refreshRunnable)
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_performance)

    private fun render(forceGpu: Boolean = false) {
        val b = _binding ?: return
        val ctx = context ?: return

        // Device identity
        val patch = Build.VERSION.SECURITY_PATCH ?: getString(R.string.perf_unknown)
        b.textDevice.text = buildString {
            append(getString(R.string.perf_soc)).append(": ").append(Build.HARDWARE).append('\n')
            append(getString(R.string.perf_board)).append(": ").append(Build.BOARD).append('\n')
            append(getString(R.string.perf_abi)).append(": ")
            append(DeviceStatsCollector.collectCpu().abi).append('\n')
            append(getString(R.string.perf_android)).append(" ")
            append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT)
            append(") · ").append(getString(R.string.perf_patch)).append(" ").append(patch)
        }

        // CPU
        val cpu = DeviceStatsCollector.collectCpu()
        b.textCpu.text = getString(R.string.perf_cores, cpu.coreCount) + "\n" +
            getString(R.string.perf_freq_range, cpu.minGHz(), cpu.maxGHz) + "\n" +
            getString(R.string.perf_freq_current, cpu.currentGHz())
        val maxKhz = cpu.maxFreqKhz.maxOrNull() ?: 0L
        val curKhz = cpu.currentFreqKhz.filter { it > 0 }.maxOrNull() ?: 0L
        b.progressCpu.setProgressCompat(
            if (maxKhz > 0) (curKhz * 100 / maxKhz).toInt().coerceIn(0, 100) else 0, true
        )

        // RAM
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val ram = DeviceStatsCollector.collectRam(am)
        b.textRam.text = getString(
            R.string.perf_ram_line, formatBytes(ram.availableBytes.let { ram.totalBytes - it }),
            formatBytes(ram.totalBytes)
        )
        b.progressRam.setProgressCompat(ram.usedPercent, true)

        // GPU (cached — EGL context creation is not free)
        if (gpuInfo == null || forceGpu) {
            gpuInfo = DeviceStatsCollector.collectGpu()
        }
        val gpu = gpuInfo!!
        b.textGpu.text = if (gpu.renderer == "Unknown") getString(R.string.perf_unknown)
        else getString(R.string.perf_gpu_line, gpu.renderer, gpu.vendor) + "\nGL " + gpu.glVersion

        // Battery
        val battery = DeviceStatsCollector.collectBattery(ctx)
        b.textBattery.text = getString(
            R.string.perf_battery_line, battery.levelPercent, battery.temperatureC,
            battery.statusLabel
        ) + " · " + battery.healthLabel + " · " +
            String.format(Locale.US, "%.2f V", battery.voltageMv / 1000.0)
        b.progressBattery.setProgressCompat(battery.levelPercent, true)

        // Uptime
        val total = DeviceStatsCollector.uptimeSeconds()
        b.textUptime.text = getString(
            R.string.perf_uptime_line,
            total / 3600, (total % 3600) / 60, total % 60
        )
    }

    private fun formatBytes(bytes: Long): String {
        val gb = bytes / 1_073_741_824.0
        return if (gb >= 1.0) String.format(Locale.US, "%.1f GB", gb)
        else String.format(Locale.US, "%.0f MB", bytes / 1_048_576.0)
    }

    private fun DeviceStatsCollector.CpuInfo.minGHz(): Double =
        (minFreqKhz.filter { it > 0 }.minOrNull() ?: 0L) / 1_000_000.0

    private fun DeviceStatsCollector.CpuInfo.maxGHz(): Double = maxGHz
    private fun DeviceStatsCollector.CpuInfo.currentGHz(): Double = currentGHz
}
