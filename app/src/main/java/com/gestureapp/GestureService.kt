package com.gestureapp

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.NotificationCompat
import kotlin.math.sqrt

class GestureService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var configManager: ConfigManager
    private lateinit var vibrationManager: VibrationManager
    private lateinit var appLauncher: AppLauncher
    private lateinit var actionExecutor: ActionExecutor
    private val zoneViews = mutableListOf<View>()

    private var screenWidth = 0
    private var screenHeight = 0
    private var density = 1f
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "gesture_service_channel"
        private const val NOTIFICATION_ID = 1001

        private var instance: GestureService? = null

        fun isRunning(context: Context): Boolean {
            return try {
                val serviceString = android.provider.Settings.Secure.getString(
                    context.contentResolver,
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
                serviceString?.contains("${context.packageName}/.GestureService") == true
            } catch (_: SecurityException) {
                false
            }
        }

        fun openSettings(context: Context) {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }

        fun refresh() {
            instance?.refreshConfiguration()
        }

        fun showEdgeIndicators(show: Boolean) {
            instance?.let { service ->
                if (show) {
                    if (service.edgeIndicatorView != null) {
                        service.edgeIndicatorView?.invalidate()
                    } else {
                        service.addEdgeIndicator()
                    }
                } else {
                    service.removeEdgeIndicator()
                }
            }
        }
    }

    private var edgeIndicatorView: View? = null
    private var edgeZonesCache: List<TriggerZone> = emptyList()

    private fun addEdgeIndicator() {
        if (edgeIndicatorView != null) return
        edgeZonesCache = configManager.loadTriggerZones().filter { it.enabled }
        if (edgeZonesCache.isEmpty()) return

        val view = object : View(this) {
            private val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val w = width.toFloat()
                val h = height.toFloat()
                val d = resources.displayMetrics.density
                val activeZones = this@GestureService.edgeZonesCache
                if (activeZones.isEmpty()) return

                val accentColor = configManager.getAccentColor()

                for (zone in activeZones) {
                    val edgeLen = when (zone.position) {
                        EdgePosition.LEFT, EdgePosition.RIGHT -> h
                        EdgePosition.BOTTOM -> w
                    }
                    val zoneH = (edgeLen * zone.sizePercent).coerceIn(60f * d, edgeLen)
                    val off = ((edgeLen - zoneH) * zone.offsetPercent).coerceIn(0f, edgeLen - zoneH)
                    val stripW = (zone.touchWidth * d * 0.5f).coerceIn(10f * d, 36f * d)

                    val rect = when (zone.position) {
                        EdgePosition.LEFT -> android.graphics.RectF(0f, off, stripW, off + zoneH)
                        EdgePosition.RIGHT -> android.graphics.RectF(w - stripW, off, w, off + zoneH)
                        EdgePosition.BOTTOM -> android.graphics.RectF(off, h - stripW, off + zoneH, h)
                    }

                    // Outer glow
                    glowPaint.color = accentColor
                    glowPaint.alpha = 60
                    val gm = 8f * d
                    canvas.drawRoundRect(
                        android.graphics.RectF(
                            rect.left - gm, rect.top - gm,
                            rect.right + gm, rect.bottom + gm
                        ), 10f * d, 10f * d, glowPaint
                    )

                    // Main strip
                    stripPaint.color = accentColor
                    stripPaint.alpha = 150
                    canvas.drawRoundRect(rect, 5f * d, 5f * d, stripPaint)
                }
            }
        }

        val params = WindowManager.LayoutParams(
            screenWidth, screenHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0; y = 0
        }

        try {
            windowManager.addView(view, params)
            edgeIndicatorView = view
        } catch (_: WindowManager.BadTokenException) {
        }
    }

    private fun removeEdgeIndicator() {
        val view = edgeIndicatorView ?: return
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
        }
        edgeIndicatorView = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        configManager = ConfigManager(this)
        vibrationManager = VibrationManager(this)
        appLauncher = AppLauncher(this, vibrationManager)
        actionExecutor = ActionExecutor(
            performGlobalAction = { actionId -> performGlobalAction(actionId) },
            appLauncher = appLauncher,
            switchToPreviousApp = { switchToPreviousApp() }
        )
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        vibrationManager.setEnabled(configManager.isVibrationEnabled())

        // Set up crash handler for the service thread
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("GestureService", "Uncaught exception on thread: ${thread.name}", throwable)
            try {
                android.widget.Toast.makeText(
                    this@GestureService,
                    "ジェスチャーサービスでエラーが発生しました",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            } catch (_: Exception) {}
        }

        density = resources.displayMetrics.density
        updateScreenMetrics()
        initFollower()
        buildOverlay()
        startForegroundService()
    }

    private fun startForegroundService() {
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("ジェスチャーナビ")
            .setContentText("バックグラウンドで動作しています")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "ジェスチャーサービス",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "ジェスチャーナビゲーションを常時動作させるための通知"
                setShowBadge(false)
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun updateScreenMetrics() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val windowMetrics = windowManager.currentWindowMetrics
            val bounds = windowMetrics.bounds
            screenWidth = bounds.width()
            screenHeight = bounds.height()
        } else {
            @Suppress("DEPRECATION")
            val displayMetrics = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(displayMetrics)
            screenWidth = displayMetrics.widthPixels
            screenHeight = displayMetrics.heightPixels
        }
    }

    private var currentPackage = ""
    private var previousPackage = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.let { pkg ->
                if (pkg != currentPackage && pkg != packageName) {
                    previousPackage = currentPackage
                    currentPackage = pkg
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        removeAllOverlays()
        removeEdgeIndicator()
        destroyFollower()
        if (instance == this) instance = null
    }

    private fun removeAllOverlays() {
        for (view in zoneViews) {
            try {
                windowManager.removeView(view)
            } catch (_: IllegalArgumentException) {
            }
        }
        zoneViews.clear()
    }

    private fun buildOverlay() {
        val zones = configManager.loadTriggerZones().filter { it.enabled }

        for (zone in zones) {
            val touchWidthDp = (zone.touchWidth * density).toInt()
            val zoneLengthPx = calculateZoneLength(zone)
            val (viewWidth, viewHeight, posX, posY) = calculateZoneBounds(zone, touchWidthDp, zoneLengthPx)

            val params = WindowManager.LayoutParams(
                viewWidth, viewHeight,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = posX
                y = posY
            }

            val touchView = View(this)
            touchView.setOnTouchListener { _, event -> handleTouch(zone, event) }

            try {
                windowManager.addView(touchView, params)
                zoneViews.add(touchView)
            } catch (_: WindowManager.BadTokenException) {
            }
        }
    }

    private fun calculateZoneLength(zone: TriggerZone): Int {
        val edgeLength = if (zone.position == EdgePosition.BOTTOM) screenWidth else screenHeight
        val minLength = (48 * density).toInt()
        return (edgeLength * zone.sizePercent).toInt().coerceIn(minLength, edgeLength)
    }

    private fun calculateZoneBounds(
        zone: TriggerZone,
        touchWidth: Int,
        zoneLength: Int
    ): IntArray {
        val edgeSize = if (zone.position == EdgePosition.BOTTOM) screenWidth else screenHeight
        val offset = ((edgeSize - zoneLength) * zone.offsetPercent).toInt()

        return when (zone.position) {
            EdgePosition.LEFT -> intArrayOf(touchWidth, zoneLength, 0, offset)
            EdgePosition.RIGHT -> intArrayOf(touchWidth, zoneLength, screenWidth - touchWidth, offset)
            EdgePosition.BOTTOM -> intArrayOf(zoneLength, touchWidth, offset, screenHeight - touchWidth)
        }
    }

    private var startX = 0f
    private var startY = 0f
    private var isTracking = false
    private var longActionTriggered = false
    private var longHoldStarted = false
    private var holdStartTime = 0L
    private var holdRunnable: Runnable? = null
    private var holdAnimRunnable: Runnable? = null
    private var lastFingerX = 0f
    private var lastFingerY = 0f
    private var touchStartTime = 0L
    private var longHoldReady = false
    private var followerView: FollowerView? = null

    // App grid mode
    private var appGridMode = false
    private var currentGridZone: TriggerZone? = null

    private fun resetTracking() {
        isTracking = false
        longActionTriggered = false
        longHoldReady = false
        appGridMode = false
        currentGridZone = null
        longHoldStarted = false
        holdRunnable?.let { mainHandler.removeCallbacks(it) }
        holdRunnable = null
        holdAnimRunnable?.let { mainHandler.removeCallbacks(it) }
        holdAnimRunnable = null
        followerView?.hideAppGrid()
        removeFollower()
    }

    private fun initFollower() {
        if (followerView != null) return
        val params = WindowManager.LayoutParams(
            screenWidth, screenHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0; y = 0
        }
        try {
            val view = FollowerView(this)
            windowManager.addView(view, params)
            view.visibility = View.GONE
            followerView = view
        } catch (_: WindowManager.BadTokenException) {
        }
    }

    private fun destroyFollower() {
        val view = followerView ?: return
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
        }
        followerView = null
    }

    private fun showFollower(zone: TriggerZone) {
        val view = followerView ?: return
        view.visibility = View.VISIBLE
        view.setup(zone.position, startX, startY, screenWidth, screenHeight, configManager.getAccentColor())
        // Immediately show initial indicator at touch point
        view.updateFinger(startX, startY, 0.001f, false, 0f)
    }

    private fun getLongThreshold(): Float {
        return configManager.getLongSwipeThreshold() * screenWidth
    }

    private fun getHoldDurationMs(): Long {
        // Per-zone hold duration; falls back to 200ms default if not set
        return (currentGridZone?.holdDurationMs ?: 200).toLong()
    }

    private fun updateFollower(rawX: Float, rawY: Float, distance: Float) {
        val view = followerView ?: return
        val longThreshold = getLongThreshold()
        val progress = (distance / longThreshold).coerceIn(0f, 1f)
        lastFingerX = rawX
        lastFingerY = rawY

        // ── Long action: triggered when BOTH hold ready AND past threshold ──
        if (longHoldReady && progress >= 1f && !longActionTriggered && !appGridMode) {
            triggerLongAction()
            if (appGridMode) return
        }

        if (appGridMode) {
            view.updateFinger(rawX, rawY, 1f, true, 1f)
            return
        }

        // Calculate hold progress for visual feedback
        val holdDurationMs = getHoldDurationMs()
        val holdProgress = when {
            longActionTriggered -> 1f
            longHoldStarted -> ((System.currentTimeMillis() - holdStartTime) / holdDurationMs.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

        view.updateFinger(rawX, rawY, progress, longActionTriggered, holdProgress)
    }

    private fun removeFollower() {
        val view = followerView ?: return
        view.visibility = View.GONE
    }

    private fun handleTouch(zone: TriggerZone, event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (isTracking) return false
                startX = event.rawX
                startY = event.rawY
                isTracking = true
                longActionTriggered = false
                longHoldReady = false
                appGridMode = false
                currentGridZone = zone
                touchStartTime = System.currentTimeMillis()
                lastFingerX = startX
                lastFingerY = startY
                showFollower(zone)

                // ── Start hold timer immediately (independent of distance) ──
                longHoldStarted = true
                holdStartTime = System.currentTimeMillis()
                val holdMs = getHoldDurationMs()
                holdRunnable = Runnable {
                    longHoldReady = true
                    // Check if already past threshold at the moment hold expires
                    if (!longActionTriggered && !appGridMode) {
                        val dist = sqrt(
                            ((lastFingerX - startX) * (lastFingerX - startX) +
                             (lastFingerY - startY) * (lastFingerY - startY)).toDouble()
                        ).toFloat()
                        if (dist >= getLongThreshold()) {
                            triggerLongAction()
                        }
                    }
                }
                mainHandler.postDelayed(holdRunnable!!, holdMs)

                // Start charging ring animation
                val animTask = Runnable {
                    if (!longHoldStarted || longActionTriggered) {
                        holdAnimRunnable = null
                        return@Runnable
                    }
                    val prog = ((System.currentTimeMillis() - holdStartTime) / holdMs.toFloat()).coerceIn(0f, 1f)
                    followerView?.updateFinger(lastFingerX, lastFingerY, 1f, false, prog)
                    holdAnimRunnable?.let { mainHandler.postDelayed(it, 33) }
                }
                holdAnimRunnable = animTask
                mainHandler.post(animTask)

                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isTracking) return false
                val deltaX = event.rawX - startX
                val deltaY = event.rawY - startY
                val distance = sqrt((deltaX * deltaX + deltaY * deltaY).toDouble()).toFloat()
                updateFollower(event.rawX, event.rawY, distance)
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isTracking) return false
                isTracking = false

                // Handle app grid mode release
                if (appGridMode) {
                    appGridMode = false
                    removeFollower()
                    val pkg = followerView?.getSelectedPackage()
                    val shortcutId = followerView?.getSelectedShortcutId() ?: ""
                    if (pkg != null) {
                        if (shortcutId.isNotEmpty()) {
                            appLauncher.launchShortcut(pkg, shortcutId)
                        } else {
                            appLauncher.launchAppByPackage(pkg)
                        }
                    }
                    currentGridZone = null
                    return true
                }

                // Cancel any pending hold
                holdRunnable?.let { mainHandler.removeCallbacks(it) }
                holdRunnable = null
                holdAnimRunnable?.let { mainHandler.removeCallbacks(it) }
                holdAnimRunnable = null

                removeFollower()
                currentGridZone = null

                val deltaX = event.rawX - startX
                val deltaY = event.rawY - startY
                val distance = sqrt((deltaX * deltaX + deltaY * deltaY).toDouble()).toFloat()

                // Only allow cancel if enough time has passed
                val cancelGraceMs = 300L
                val touchDuration = System.currentTimeMillis() - touchStartTime
                val cancelThreshold = 20 * density
                if (touchDuration >= cancelGraceMs && distance < cancelThreshold) {
                    vibrationManager.vibrate(8L)
                    return true
                }

                val swipeThreshold = 20 * density
                val actionSlot = if (distance > swipeThreshold) actionExecutor.resolveAction(zone, longActionTriggered) else zone.actions.firstOrNull()
                if (actionSlot != null) {
                    val slotIdx = if (longActionTriggered) 1 else 0
                    if (slotIdx == 1) vibrationManager.vibrate(10L)
                    actionExecutor.executeAction(actionSlot, zone, slotIdx)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_OUTSIDE -> {
                resetTracking()
                return true
            }
        }
        return false
    }

    /** Trigger long action visual feedback and check for app grid mode */
    private fun triggerLongAction() {
        longActionTriggered = true
        followerView?.updateFinger(lastFingerX, lastFingerY, 1f, true, 1f)
        vibrationManager.vibrate(20L)
        mainHandler.postDelayed({ vibrationManager.vibrate(20L) }, 35)

        val longAction = currentGridZone?.actions?.getOrNull(1)
        if (longAction == ActionType.LAUNCH_APP && currentGridZone != null) {
            appGridMode = true
            loadAppGrid(currentGridZone!!)
        }
    }

    private fun switchToPreviousApp() {
        if (previousPackage.isEmpty()) return
        try {
            val intent = packageManager.getLaunchIntentForPackage(previousPackage)
            if (intent != null) {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } catch (_: Exception) {
        }
    }

    private fun loadAppGrid(zone: TriggerZone) {
        val packages = zone.appPackages.filter { it.isNotBlank() }
        if (packages.isEmpty()) return

        val items = mutableListOf<AppGridInfo>()
        for ((i, pkg) in packages.withIndex()) {
            val shortcutId = zone.appShortcutIds.getOrElse(i) { "" }
            if (shortcutId.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                // Load shortcut info
                val scInfo = appLauncher.resolveShortcut(pkg, shortcutId)
                if (scInfo != null) {
                    val label = scInfo.shortLabel?.toString() ?: scInfo.longLabel?.toString() ?: pkg
                    var icon: android.graphics.drawable.Drawable? = null
                    try {
                        val launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                        icon = launcherApps.getShortcutIconDrawable(scInfo, 0)
                    } catch (_: Exception) {}
                    if (icon == null) {
                        icon = android.graphics.drawable.ColorDrawable(
                            android.graphics.Color.argb(100, 100, 100, 100)
                        )
                    }
                    items.add(AppGridInfo(pkg, label, icon, shortcutId))
                } else {
                    appLauncher.addAppToGrid(pkg, items)
                }
            } else {
                appLauncher.addAppToGrid(pkg, items)
            }
        }

        if (items.isEmpty()) return

        followerView?.let { view ->
            view.showAppGrid(items, zone.position)
            view.repositionGrid(lastFingerX, lastFingerY)
            view.updateFinger(lastFingerX, lastFingerY, 1f, true, 1f)
        }
        vibrationManager.vibrate(20L)
    }

    fun refreshConfiguration() {
        vibrationManager.setEnabled(configManager.isVibrationEnabled())
        removeAllOverlays()
        destroyFollower()
        updateScreenMetrics()
        initFollower()
        buildOverlay()
        // Update edge indicator cache (avoid I/O in onDraw)
        edgeZonesCache = configManager.loadTriggerZones().filter { it.enabled }
        edgeIndicatorView?.invalidate()
    }
}
