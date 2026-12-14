package dev.kazzu.godpanel.core

import android.os.Build
import android.os.SystemClock
import android.view.Choreographer

/**
 * Choreographer-driven frame meter. Feeds [RunningStats] with per-frame
 * times and notifies listeners on the main thread.
 *
 * Used by the FPS Information screen and the floating FPS chip.
 */
class FpsMeter : Choreographer.FrameCallback {

    fun interface Listener {
        fun onFrame(frameTimeMs: Double, instantFps: Int, averageFps: Int)
    }

    private var choreographer: Choreographer? = null
    private var lastFrameNanos = 0L
    private val stats = RunningStats(capacity = 300)
    private val listeners = linkedSetOf<Listener>()

    @Volatile
    var running = false
        private set

    val averageFps: Int get() = stats.averageFps()
    val frameStats: RunningStats get() = stats

    fun addListener(listener: Listener) {
        listeners += listener
    }

    fun removeListener(listener: Listener) {
        listeners -= listener
    }

    fun start() {
        if (running) return
        running = true
        stats.clear()
        lastFrameNanos = 0L
        val choreo = Choreographer.getInstance()
        choreographer = choreo
        choreo.postFrameCallback(this)
    }

    fun stop() {
        running = false
        choreographer?.removeFrameCallback(this)
        choreographer = null
        lastFrameNanos = 0L
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (lastFrameNanos != 0L) {
            val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000.0
            // Ignore pathological deltas (app was paused, debugger attach, …).
            if (deltaMs in 0.5..2_000.0) {
                stats.add(deltaMs)
                val instant = if (deltaMs > 0) (1000.0 / deltaMs).toInt() else 0
                val avg = stats.averageFps()
                listeners.toList().forEach { it.onFrame(deltaMs, instant, avg) }
            }
        }
        lastFrameNanos = frameTimeNanos
        choreographer?.postFrameCallback(this)
    }
}

/**
 * Reads real device properties for the Gaming Performance screen.
 * Every read is individually guarded so a single unreadable sysfs node
 * never crashes the collector.
 */
object DeviceStatsCollector {

    data class CpuInfo(
        val coreCount: Int,
        val minFreqKhz: List<Long>,
        val maxFreqKhz: List<Long>,
        val currentFreqKhz: List<Long>,
        val abi: String
    ) {
        val maxGHz: Double get() = (maxFreqKhz.maxOrNull() ?: 0L) / 1_000_000.0
        val currentGHz: Double
            get() = (currentFreqKhz.filter { it > 0 }.maxOrNull() ?: 0L) / 1_000_000.0
    }

    data class RamInfo(
        val totalBytes: Long,
        val availableBytes: Long
    ) {
        val usedPercent: Int
            get() = if (totalBytes <= 0) 0
            else (((totalBytes - availableBytes) * 100) / totalBytes).toInt()
    }

    data class BatteryInfo(
        val levelPercent: Int,
        val temperatureC: Double,
        val voltageMv: Int,
        val statusLabel: String,
        val healthLabel: String,
        val isCharging: Boolean
    )

    data class GpuInfo(val vendor: String, val renderer: String, val glVersion: String)

    fun collectCpu(): CpuInfo {
        val cores = Runtime.getRuntime().availableProcessors()
        val max = (0 until cores).map { readLong("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq") }
        val min = (0 until cores).map { readLong("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_min_freq") }
        val cur = (0 until cores).map { readLong("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq") }
        val present = readLong("/sys/devices/system/cpu/present").toInt().let {
            if (it > 0) it else cores
        }
        return CpuInfo(
            coreCount = if (present > 0) present else cores,
            minFreqKhz = min,
            maxFreqKhz = max,
            currentFreqKhz = cur,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: Build.CPU_ABI
        )
    }

    fun collectRam(manager: android.app.ActivityManager): RamInfo {
        val info = android.app.ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return RamInfo(totalBytes = info.totalMem, availableBytes = info.availMem)
    }

    fun collectBattery(context: android.content.Context): BatteryInfo {
        val intent = context.registerReceiver(
            null,
            android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
        )
        val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
        val tempTenths = intent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltage = intent?.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val status = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        val health = intent?.getIntExtra(android.os.BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
            status == android.os.BatteryManager.BATTERY_STATUS_FULL
        return BatteryInfo(
            levelPercent = if (scale > 0) (level * 100) / scale else 0,
            temperatureC = tempTenths / 10.0,
            voltageMv = voltage,
            statusLabel = when (status) {
                android.os.BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                android.os.BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                android.os.BatteryManager.BATTERY_STATUS_FULL -> "Full"
                android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
                else -> "Unknown"
            },
            healthLabel = when (health) {
                android.os.BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                android.os.BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                android.os.BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                android.os.BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
                android.os.BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> "Unknown"
            },
            isCharging = charging
        )
    }

    /**
     * Queries the GPU through a throwaway EGL context. Safe to call on the
     * main thread; failures return placeholder strings instead of throwing.
     */
    fun collectGpu(): GpuInfo {
        return try {
            val egl = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY)
            if (egl == android.opengl.EGL14.EGL_NO_DISPLAY) {
                return GpuInfo("Unknown", "Unknown", "Unknown")
            }
            val version = IntArray(2)
            android.opengl.EGL14.eglInitialize(egl, version, 0, version, 1)
            val configAttr = intArrayOf(
                android.opengl.EGL14.EGL_RENDERABLE_TYPE, android.opengl.EGL14.EGL_OPENGL_ES2_BIT,
                android.opengl.EGL14.EGL_SURFACE_TYPE, android.opengl.EGL14.EGL_PBUFFER_BIT,
                android.opengl.EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val numConfigs = IntArray(1)
            android.opengl.EGL14.eglChooseConfig(
                egl, configAttr, 0, configs, 0, 1, numConfigs, 0
            )
            val config = configs.firstOrNull()
            if (config == null) {
                android.opengl.EGL14.eglTerminate(egl)
                return GpuInfo("Unknown", "Unknown", "Unknown")
            }
            val ctxAttr = intArrayOf(
                android.opengl.EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                android.opengl.EGL14.EGL_NONE
            )
            val ctx = android.opengl.EGL14.eglCreateContext(egl, config, android.opengl.EGL14.EGL_NO_CONTEXT, ctxAttr, 0)
            val surfaceAttr = intArrayOf(
                android.opengl.EGL14.EGL_WIDTH, 1,
                android.opengl.EGL14.EGL_HEIGHT, 1,
                android.opengl.EGL14.EGL_NONE
            )
            val surface = android.opengl.EGL14.eglCreatePbufferSurface(egl, config, surfaceAttr, 0)
            val madeCurrent = ctx != android.opengl.EGL14.EGL_NO_CONTEXT &&
                surface != android.opengl.EGL14.EGL_NO_SURFACE &&
                android.opengl.EGL14.eglMakeCurrent(egl, surface, surface, ctx)
            val info = if (madeCurrent) {
                GpuInfo(
                    vendor = glString(android.opengl.GLES20.GL_VENDOR),
                    renderer = glString(android.opengl.GLES20.GL_RENDERER),
                    glVersion = glString(android.opengl.GLES20.GL_VERSION)
                )
            } else {
                GpuInfo("Unknown", "Unknown", "Unknown")
            }
            if (madeCurrent) {
                android.opengl.EGL14.eglMakeCurrent(
                    egl, android.opengl.EGL14.EGL_NO_SURFACE,
                    android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_CONTEXT
                )
            }
            if (surface != android.opengl.EGL14.EGL_NO_SURFACE) android.opengl.EGL14.eglDestroySurface(egl, surface)
            if (ctx != android.opengl.EGL14.EGL_NO_CONTEXT) android.opengl.EGL14.eglDestroyContext(egl, ctx)
            android.opengl.EGL14.eglTerminate(egl)
            info
        } catch (t: Throwable) {
            GpuInfo("Unknown", "Unknown", "Unknown")
        }
    }

    private fun glString(id: Int): String = try {
        android.opengl.GLES20.glGetString(id) ?: "Unknown"
    } catch (t: Throwable) {
        "Unknown"
    }

    fun uptimeSeconds(): Long = SystemClock.elapsedRealtime() / 1000

    private fun readLong(path: String): Long = try {
        java.io.File(path).takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L
    } catch (t: Throwable) {
        0L
    }
}

/**
 * Snapshot of the display's supported refresh rates for the
 * Refresh Rate Information module.
 */
object RefreshRateInfo {

    data class Mode(val width: Int, val height: Int, val refreshRateHz: Float, val preferred: Boolean)

    fun currentHz(display: android.view.Display): Float = display.refreshRate

    fun supportedModes(display: android.view.Display): List<Mode> {
        val modes = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            display.supportedModes
                .map {
                    Mode(
                        width = it.physicalWidth,
                        height = it.physicalHeight,
                        refreshRateHz = it.refreshRate,
                        preferred = it == display.mode
                    )
                }
                .distinctBy { it.refreshRateHz to it.width to it.height }
                .sortedWith(compareByDescending<Mode> { it.preferred }.thenByDescending { it.refreshRateHz })
        } else {
            val size = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getRealSize(size)
            listOf(
                Mode(
                    width = size.x,
                    height = size.y,
                    refreshRateHz = display.refreshRate,
                    preferred = true
                )
            )
        }
        return modes
    }

    fun allRefreshRates(display: android.view.Display): List<Float> =
        supportedModes(display).map { it.refreshRateHz }.distinct().sortedDescending()
}
