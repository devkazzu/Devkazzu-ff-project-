package dev.kazzu.godpanel.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.DeviceStatsCollector
import dev.kazzu.godpanel.databinding.FragmentDashboardBinding
import dev.kazzu.godpanel.overlay.OverlayService
import dev.kazzu.godpanel.ui.modules.AimTrainerFragment
import dev.kazzu.godpanel.ui.modules.CrosshairFragment
import dev.kazzu.godpanel.ui.modules.DpiFragment
import dev.kazzu.godpanel.ui.modules.FpsFragment
import dev.kazzu.godpanel.ui.modules.PerformanceFragment
import dev.kazzu.godpanel.ui.modules.RefreshRateFragment
import dev.kazzu.godpanel.ui.modules.SensitivityFragment
import dev.kazzu.godpanel.ui.modules.ThemeFragment
import dev.kazzu.godpanel.ui.modules.TouchTestFragment

/** One dashboard tile (string resources resolved by the adapter). */
data class ModuleEntry(
    val titleRes: Int,
    val descRes: Int,
    val iconRes: Int,
    val factory: () -> Fragment
)

object ModuleCatalog {
    fun entries(): List<ModuleEntry> = listOf(
        ModuleEntry(R.string.module_performance, R.string.module_performance_desc,
            R.drawable.ic_module_performance) { PerformanceFragment() },
        ModuleEntry(R.string.module_sensitivity, R.string.module_sensitivity_desc,
            R.drawable.ic_module_sensitivity) { SensitivityFragment() },
        ModuleEntry(R.string.module_dpi, R.string.module_dpi_desc,
            R.drawable.ic_module_dpi) { DpiFragment() },
        ModuleEntry(R.string.module_touch, R.string.module_touch_desc,
            R.drawable.ic_module_touch) { TouchTestFragment() },
        ModuleEntry(R.string.module_fps, R.string.module_fps_desc,
            R.drawable.ic_module_fps) { FpsFragment() },
        ModuleEntry(R.string.module_refresh, R.string.module_refresh_desc,
            R.drawable.ic_module_refresh) { RefreshRateFragment() },
        ModuleEntry(R.string.module_aim, R.string.module_aim_desc,
            R.drawable.ic_module_aim) { AimTrainerFragment() },
        ModuleEntry(R.string.module_crosshair, R.string.module_crosshair_desc,
            R.drawable.ic_module_crosshair) { CrosshairFragment() },
        ModuleEntry(R.string.module_theme, R.string.module_theme_desc,
            R.drawable.ic_module_theme) { ThemeFragment() },
        ModuleEntry(R.string.module_settings, R.string.module_settings_desc,
            R.drawable.ic_module_settings) { SettingsFragment() },
        ModuleEntry(R.string.module_about, R.string.module_about_desc,
            R.drawable.ic_module_about) { AboutFragment() }
    )
}

class DashboardFragment : Fragment(), Destination {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // Notification preference is honoured by the service either way;
            // granting simply lets the persistent notification appear.
            if (OverlayService.isRunning) OverlayService.refreshNotification(requireContext())
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.moduleGrid.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.moduleGrid.adapter = ModuleAdapter(ModuleCatalog.entries()) { entry ->
            (activity as? MainActivity)?.openDestination(entry.factory())
        }
        binding.moduleGrid.isNestedScrollingEnabled = false

        binding.overlayAction.setOnClickListener { onOverlayAction() }
        renderDeviceSummary(binding.deviceSummary)
    }

    override fun onStart() {
        super.onStart()
        renderOverlayStatus()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.nav_dashboard)

    private fun renderOverlayStatus() {
        val context = context ?: return
        val canDraw = Settings.canDrawOverlays(context)
        val running = OverlayService.isRunning
        val status = when {
            !canDraw -> getString(R.string.dash_overlay_permission_missing)
            running -> getString(R.string.dash_overlay_running)
            else -> getString(R.string.dash_overlay_stopped)
        }
        binding.overlayStatus.text = status
        binding.overlayAction.setText(
            when {
                !canDraw -> R.string.dash_overlay_action_grant
                running -> R.string.dash_overlay_action_stop
                else -> R.string.dash_overlay_action_start
            }
        )
    }

    private fun onOverlayAction() {
        val context = requireContext()
        when {
            !Settings.canDrawOverlays(context) -> {
                (activity as? MainActivity)?.openPermissionScreen()
            }
            OverlayService.isRunning -> {
                OverlayService.stop(context)
            }
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                OverlayService.start(context)
            }
        }
        binding.root.postDelayed({ if (isAdded) renderOverlayStatus() }, 350)
    }

    private fun renderDeviceSummary(target: LinearLayout) {
        target.removeAllViews()
        val cpu = DeviceStatsCollector.collectCpu()
        val ram = DeviceStatsCollector.collectRam(
            requireContext().getSystemService(android.app.ActivityManager::class.java)
        )
        val lines = listOf(
            getString(R.string.perf_soc) + ": " + android.os.Build.HARDWARE +
                " · " + cpu.coreCount + " cores · " +
                String.format(java.util.Locale.US, "%.2f GHz max", cpu.maxGHz),
            getString(R.string.perf_ram) + ": " + formatBytes(ram.totalBytes) + " total · " +
                ram.usedPercent + "% used",
            getString(R.string.perf_abi) + ": " + cpu.abi + " · " +
                getString(R.string.perf_android) + " " + android.os.Build.VERSION.RELEASE
        )
        lines.forEach { text ->
            val tv = TextView(requireContext())
            tv.text = text
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.dk_text_secondary))
            tv.textSize = 13f
            tv.setPadding(0, 6, 0, 0)
            target.addView(tv)
        }
    }

    private fun formatBytes(bytes: Long): String {
        val gb = bytes / 1_073_741_824.0
        return if (gb >= 1.0) String.format(java.util.Locale.US, "%.1f GB", gb)
        else String.format(java.util.Locale.US, "%.0f MB", bytes / 1_048_576.0)
    }
}

private class ModuleAdapter(
    private val items: List<ModuleEntry>,
    private val onClick: (ModuleEntry) -> Unit
) : RecyclerView.Adapter<ModuleAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: android.widget.ImageView = view.findViewById(R.id.moduleIcon)
        val title: TextView = view.findViewById(R.id.moduleTitle)
        val desc: TextView = view.findViewById(R.id.moduleDesc)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dashboard_card, parent, false)
        return Holder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context
        holder.icon.setImageResource(item.iconRes)
        holder.title.text = ctx.getString(item.titleRes)
        holder.desc.text = ctx.getString(item.descRes)
        holder.itemView.setOnClickListener { onClick(item) }
    }
}
