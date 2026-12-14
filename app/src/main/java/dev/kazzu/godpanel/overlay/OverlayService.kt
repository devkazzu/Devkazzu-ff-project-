package dev.kazzu.godpanel.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.MainActivity
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.FpsMeter
import dev.kazzu.godpanel.core.RefreshRateInfo
import dev.kazzu.godpanel.core.ThemeManager
import dev.kazzu.godpanel.databinding.ViewOverlayChipBinding
import dev.kazzu.godpanel.databinding.ViewOverlayPanelBinding
import dev.kazzu.godpanel.ui.views.CrosshairView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Foreground overlay service hosting every floating window:
 *
 *  - draggable bubble (tap → panel, drag → edge snap),
 *  - expandable control panel (minimise / close / widget toggles),
 *  - FPS and refresh-rate chips (draggable, persisted positions),
 *  - fullscreen crosshair layer driven by the Crosshair Studio config.
 *
 * Windows are added exactly once, removed on teardown and re-created only
 * after an explicit command, which prevents duplicate overlay windows.
 */
class OverlayService : android.app.Service() {

    companion object {
        const val EXTRA_COMMAND = "command"
        const val CMD_STOP = "stop"
        const val CMD_REFRESH = "refresh"
        const val CMD_REFRESH_NOTIFICATION = "refresh_notification"

        @Volatile
        var isRunning: Boolean = false
            private set

        private const val CHANNEL_ID = "devkazzu.overlay"
        private const val NOTIFICATION_ID = 4201

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            if (!isRunning) return
            context.startService(
                Intent(context, OverlayService::class.java)
                    .putExtra(EXTRA_COMMAND, CMD_STOP)
            )
        }

        fun sendCommand(context: Context, command: String) {
            if (!isRunning) return
            context.startService(
                Intent(context, OverlayService::class.java)
                    .putExtra(EXTRA_COMMAND, command)
            )
        }

        /** True when the service runs and the crosshair flag is enabled. */
        fun isCrosshairVisible(): Boolean =
            isRunning && DevkazzuApp.container().settings.crosshairOverlayVisible

        fun setCrosshairVisible(context: Context, visible: Boolean) {
            val settings = DevkazzuApp.container().settings
            settings.crosshairOverlayVisible = visible
            when {
                visible && !isRunning -> start(context)
                isRunning -> sendCommand(context, CMD_REFRESH)
                // Service not running: flag persists for the next start.
                else -> Unit
            }
        }

        /** Re-reads persisted overlay configuration (crosshair, positions…). */
        fun pushOverlayConfig(context: Context) = sendCommand(context, CMD_REFRESH)

        fun refreshNotification(context: Context) =
            sendCommand(context, CMD_REFRESH_NOTIFICATION)
    }

    private lateinit var windowManager: WindowManager
    private lateinit var themedContext: Context
    private val handler = Handler(Looper.getMainLooper())

    private var bubbleView: View? = null
    private var panelBinding: ViewOverlayPanelBinding? = null
    private var fpsChip: TextView? = null
    private var hzChip: TextView? = null
    private var crosshairView: CrosshairView? = null

    private val fpsMeter = FpsMeter()
    private var displayListener: DisplayManager.DisplayListener? = null

    private val settings get() = DevkazzuApp.container().settings
    private val crosshairRepository get() = DevkazzuApp.container().crosshair
    private val themeManager get() = DevkazzuApp.container().themeManager

    // ---------------------------------------------------------------- lifecycle

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        themedContext = ContextThemeWrapper(applicationContext, themeManager.currentTheme())

        createChannel()
        startAsForeground()

        fpsMeter.addListener { _, _, average ->
            handler.post {
                val text = getString(R.string.overlay_fps_value, average)
                fpsChip?.text = text
                panelBinding?.panelFps?.text = text
            }
        }

        addBubble()
        if (settings.autoShowFps) setFpsVisible(true)
        if (settings.crosshairOverlayVisible) addCrosshair()

        registerDisplayListener()
        handler.post(permissionWatchdog)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopEverything()
            return START_NOT_STICKY
        }
        when (intent?.getStringExtra(EXTRA_COMMAND)) {
            CMD_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            CMD_REFRESH -> refreshConfiguration()
            CMD_REFRESH_NOTIFICATION -> ServiceCompat.startForeground(
                this, NOTIFICATION_ID, buildNotification(), foregroundServiceType()
            )
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        displayListener?.let {
            getSystemService(DisplayManager::class.java).unregisterDisplayListener(it)
        }
        displayListener = null
        fpsMeter.stop()
        removeAllViews()
        isRunning = false
        super.onDestroy()
    }

    // ---------------------------------------------------------------- windows

    private fun addBubble() {
        if (bubbleView != null) return
        val sizePx = (56 * resources.displayMetrics.density).toInt()
        val view = LayoutInflater.from(themedContext)
            .inflate(R.layout.view_overlay_bubble, null, false)
        val params = baseParams(sizePx, sizePx).apply {
            gravity = Gravity.TOP or Gravity.START
            restoreBubblePosition(this, sizePx)
        }
        attachDragBehaviour(view, params, isBubble = true)
        windowManager.addView(view, params)
        bubbleView = view
    }

    private fun showPanel() {
        if (panelBinding != null) return
        hideBubble()

        val binding = ViewOverlayPanelBinding.inflate(
            LayoutInflater.from(themedContext), null, false
        )
        val params = baseParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val bubble = lastBubblePosition()
            x = clampX(bubble.first, dp(280))
            y = clampY(bubble.second + dp(64), dp(340))
        }

        bindPanel(binding)
        windowManager.addView(binding.root, params)
        panelBinding = binding

        if (themeManager.animationsEnabled) {
            binding.root.alpha = 0f
            binding.root.scaleX = 0.85f
            binding.root.scaleY = 0.85f
            binding.root.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(180).start()
        } else {
            binding.root.alpha = 1f
        }
        attachPanelDrag(binding, params)
    }

    private fun hidePanel(animate: Boolean) {
        val binding = panelBinding ?: return
        panelBinding = null
        val remove = {
            runCatching { windowManager.removeView(binding.root) }
            showBubble()
        }
        if (animate && themeManager.animationsEnabled) {
            binding.root.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f)
                .setDuration(140).withEndAction(remove).start()
        } else {
            remove()
        }
        // The panel's live meter is no longer needed once it is hidden,
        // unless the floating FPS chip still consumes it.
        if (!settings.fpsOverlayVisible) fpsMeter.stop()
    }

    private fun hideBubble() {
        val view = bubbleView ?: return
        bubbleView = null
        runCatching { windowManager.removeView(view) }
    }

    private fun showBubble() {
        addBubble()
    }

    private fun bindPanel(binding: ViewOverlayPanelBinding) {
        val haptics = settings.hapticsEnabled
        binding.btnClose.setOnClickListener {
            if (haptics) it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            stopEverything()
        }
        binding.btnMinimize.setOnClickListener {
            if (haptics) it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            hidePanel(animate = true)
        }
        binding.btnOpenApp.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            startActivity(intent)
            hidePanel(animate = true)
        }

        binding.toggleFps.setOnClickListener {
            setFpsVisible(!settings.fpsOverlayVisible)
            refreshPanelButtons()
        }
        binding.toggleHz.setOnClickListener {
            setHzVisible(!settings.hzOverlayVisible)
            refreshPanelButtons()
        }
        binding.toggleCrosshair.setOnClickListener {
            val target = !settings.crosshairOverlayVisible
            settings.crosshairOverlayVisible = target
            if (target) addCrosshair() else removeCrosshair()
            refreshPanelButtons()
        }

        refreshPanelButtons()

        if (!fpsMeter.running) fpsMeter.start()
        updateHzLabels()
    }

    private fun refreshPanelButtons() {
        val b = panelBinding ?: return
        b.toggleFps.alpha = if (settings.fpsOverlayVisible) 1f else 0.6f
        b.toggleHz.alpha = if (settings.hzOverlayVisible) 1f else 0.6f
        b.toggleCrosshair.alpha = if (settings.crosshairOverlayVisible) 1f else 0.6f
    }

    private fun setFpsVisible(visible: Boolean) {
        settings.fpsOverlayVisible = visible
        if (visible) {
            addFpsChip()
            if (!fpsMeter.running) fpsMeter.start()
        } else {
            removeFpsChip()
        }
        refreshPanelButtons()
    }

    private fun setHzVisible(visible: Boolean) {
        settings.hzOverlayVisible = visible
        if (visible) {
            addHzChip()
            handler.postDelayed(hzTicker, 1_000)
        } else {
            removeHzChip()
            handler.removeCallbacks(hzTicker)
        }
        refreshPanelButtons()
    }

    // ---------------------------------------------------------------- chips

    private fun addFpsChip() {
        if (fpsChip != null) return
        val chip = ViewOverlayChipBinding.inflate(
            LayoutInflater.from(themedContext), null, false
        ).root as TextView
        val params = baseParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clampX((settings.fpsPosX * screenSize().x).toInt(), dp(140))
            y = clampY((settings.fpsPosY * screenSize().y).toInt(), dp(60))
        }
        chip.text = getString(R.string.overlay_fps_value, fpsMeter.averageFps)
        attachDragBehaviour(chip, params, isBubble = false) { normX, normY ->
            settings.fpsPosX = normX
            settings.fpsPosY = normY
        }
        windowManager.addView(chip, params)
        fpsChip = chip
    }

    private fun removeFpsChip() {
        val chip = fpsChip ?: return
        fpsChip = null
        runCatching { windowManager.removeView(chip) }
        if (panelBinding == null) fpsMeter.stop()
    }

    private fun addHzChip() {
        if (hzChip != null) return
        val chip = ViewOverlayChipBinding.inflate(
            LayoutInflater.from(themedContext), null, false
        ).root as TextView
        val params = baseParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clampX((settings.fpsPosX * screenSize().x).toInt(), dp(140))
            y = clampY((settings.fpsPosY * screenSize().y).toInt() + dp(48), dp(60))
        }
        chip.text = getString(R.string.overlay_refresh_value, currentHz())
        attachDragBehaviour(chip, params, isBubble = false)
        windowManager.addView(chip, params)
        hzChip = chip
    }

    private fun removeHzChip() {
        val chip = hzChip ?: return
        hzChip = null
        runCatching { windowManager.removeView(chip) }
    }

    private val hzTicker = object : Runnable {
        override fun run() {
            updateHzLabels()
            if (hzChip != null) handler.postDelayed(this, 1_000)
        }
    }

    private fun updateHzLabels() {
        val hz = currentHz()
        hzChip?.text = getString(R.string.overlay_refresh_value, hz)
        panelBinding?.panelHz?.text = getString(R.string.overlay_refresh_value, hz)
        panelBinding?.panelFps?.text =
            getString(R.string.overlay_fps_value, fpsMeter.averageFps)
    }

    private fun currentHz(): Float {
        val display = getSystemService(DisplayManager::class.java)
            .getDisplay(android.view.Display.DEFAULT_DISPLAY)
        return display?.let { RefreshRateInfo.currentHz(it) } ?: 0f
    }

    // ---------------------------------------------------------------- crosshair

    private fun addCrosshair() {
        if (crosshairView != null) return
        val view = CrosshairView(themedContext).apply {
            config = crosshairRepository.load()
        }
        val params = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        ).apply {
            gravity = Gravity.CENTER
            flags = flags or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            x = dp(settings.crosshairOffsetX.toInt())
            y = dp(settings.crosshairOffsetY.toInt())
        }
        windowManager.addView(view, params)
        crosshairView = view
    }

    private fun removeCrosshair() {
        val view = crosshairView ?: return
        crosshairView = null
        runCatching { windowManager.removeView(view) }
    }

    // ---------------------------------------------------------------- helpers

    private fun refreshConfiguration() {
        crosshairView?.config = crosshairRepository.load()
        if (settings.fpsOverlayVisible && fpsChip == null) setFpsVisible(true)
        if (!settings.fpsOverlayVisible && fpsChip != null) setFpsVisible(false)
        if (settings.hzOverlayVisible && hzChip == null) setHzVisible(true)
        if (!settings.hzOverlayVisible && hzChip != null) setHzVisible(false)
        if (settings.crosshairOverlayVisible && crosshairView == null) addCrosshair()
        if (!settings.crosshairOverlayVisible && crosshairView != null) removeCrosshair()
        updateHzLabels()
    }

    private fun baseParams(width: Int, height: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            width,
            height,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun screenSize(): Point {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            Point(bounds.width(), bounds.height())
        } else {
            val point = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getSize(point)
            point
        }
    }

    private fun clampX(x: Int, viewWidth: Int): Int =
        x.coerceIn(0, max(0, screenSize().x - viewWidth))

    private fun clampY(y: Int, viewHeight: Int): Int =
        y.coerceIn(0, max(0, screenSize().y - viewHeight))

    private var lastBubble = Point(-1, -1)

    private fun lastBubblePosition(): Point {
        val view = bubbleView
        if (view != null && view.layoutParams is WindowManager.LayoutParams) {
            val p = view.layoutParams as WindowManager.LayoutParams
            if (p.x >= 0 || p.y >= 0) return Point(p.x, p.y)
        }
        if (lastBubble.x >= 0) return lastBubble
        val size = screenSize()
        val startX = if (settings.dockLeft) dp(8) else size.x - dp(64)
        val startY = size.y / 3
        return Point(startX, startY)
    }

    private fun restoreBubblePosition(params: WindowManager.LayoutParams, sizePx: Int) {
        val size = screenSize()
        val savedX = settings.bubblePosX
        val savedY = settings.bubblePosY
        if (savedX >= 0f && savedY >= 0f) {
            params.x = clampX((savedX * size.x).toInt(), sizePx)
            params.y = clampY((savedY * size.y).toInt(), sizePx)
        } else {
            params.x = clampX(
                if (settings.dockLeft) dp(8) else size.x - sizePx - dp(8), sizePx
            )
            params.y = size.y / 3
        }
        lastBubble = Point(params.x, params.y)
    }

    private fun persistBubble(params: WindowManager.LayoutParams, sizePx: Int) {
        val size = screenSize()
        if (size.x > 0 && size.y > 0) {
            settings.bubblePosX = params.x.toFloat() / size.x
            settings.bubblePosY = params.y.toFloat() / size.y
        }
        lastBubble = Point(params.x, params.y)
    }

    /**
     * Shared drag/tap behaviour for the bubble and both chips.
     * A touch that stays under the slop threshold counts as a tap.
     */
    private fun attachDragBehaviour(
        view: View,
        params: WindowManager.LayoutParams,
        isBubble: Boolean,
        onReleased: ((normX: Float, normY: Float) -> Unit)? = null
    ) {
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                    }
                    if (dragging) {
                        val viewW = v.width
                        val viewH = v.height
                        params.x = clampX((startX + dx).toInt(), viewW)
                        params.y = clampY((startY + dy).toInt(), viewH)
                        runCatching { windowManager.updateViewLayout(v, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!dragging) {
                        if (settings.hapticsEnabled) {
                            v.performHapticFeedback(
                                android.view.HapticFeedbackConstants.KEYBOARD_TAP
                            )
                        }
                        if (isBubble) {
                            showPanel()
                        } else {
                            onReleased?.let {
                                val size = screenSize()
                                it(
                                    params.x.toFloat() / max(1, size.x),
                                    params.y.toFloat() / max(1, size.y)
                                )
                            }
                        }
                    } else if (isBubble) {
                        snapBubbleToEdge(v, params)
                    } else {
                        val size = screenSize()
                        onReleased?.invoke(
                            params.x.toFloat() / max(1, size.x),
                            params.y.toFloat() / max(1, size.y)
                        )
                    }
                    true
                }
                else -> false
            }
        }
    }

    /** Animates the bubble to the nearer horizontal edge after a drag. */
    private fun snapBubbleToEdge(view: View, params: WindowManager.LayoutParams) {
        val size = screenSize()
        val viewW = view.width
        val targetX = if (params.x + viewW / 2f < size.x / 2f) {
            0
        } else {
            size.x - viewW
        }
        val fromX = params.x
        val animator = android.animation.ValueAnimator.ofInt(fromX, targetX).apply {
            duration = if (themeManager.animationsEnabled) 160 else 0
            addUpdateListener {
                params.x = it.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
        }
        animator.start()
        handler.postDelayed({
            persistBubble(params, viewW)
        }, 180)
    }

    private fun attachPanelDrag(binding: ViewOverlayPanelBinding, params: WindowManager.LayoutParams) {
        val handle = binding.dragHandle
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0

        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > slop || abs(dy) > slop) {
                        params.x = clampX((startX + dx).toInt(), binding.root.width)
                        params.y = clampY((startY + dy).toInt(), binding.root.height)
                        runCatching { windowManager.updateViewLayout(binding.root, params) }
                    }
                    true
                }
                else -> false
            }
        }
    }

    // ---------------------------------------------------------------- service bits

    private fun foregroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

    private fun startAsForeground() {
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(), foregroundServiceType()
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getForegroundService(
            this, 11,
            Intent(this, OverlayService::class.java).putExtra(EXTRA_COMMAND, CMD_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_open_app, getString(R.string.overlay_action_open), openIntent
                ).build()
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_close, getString(R.string.overlay_action_stop), stopIntent
                ).build()
            )
            .build()
    }

    private val permissionWatchdog = object : Runnable {
        override fun run() {
            if (!Settings.canDrawOverlays(this@OverlayService)) {
                stopEverything()
            } else {
                handler.postDelayed(this, 5_000)
            }
        }
    }

    private fun registerDisplayListener() {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}
            override fun onDisplayRemoved(displayId: Int) {}
            override fun onDisplayChanged(displayId: Int) {
                handler.post { updateHzLabels() }
            }
        }
        getSystemService(DisplayManager::class.java).registerDisplayListener(listener, handler)
        displayListener = listener
    }

    private fun stopEverything() {
        handler.removeCallbacksAndMessages(null)
        if (settings.hzOverlayVisible) handler.removeCallbacks(hzTicker)
        hidePanel(animate = false)
        stopSelf()
    }

    private fun removeAllViews() {
        listOfNotNull(bubbleView, fpsChip, hzChip, crosshairView).forEach { view ->
            runCatching { windowManager.removeView(view) }
        }
        bubbleView = null
        fpsChip = null
        hzChip = null
        crosshairView = null
        panelBinding?.let { runCatching { windowManager.removeView(it.root) } }
        panelBinding = null
    }
}
