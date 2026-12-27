package io.github.yumedebug.assistivetouch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/**
 * Floating button + menu drawn with SYSTEM_ALERT_WINDOW.
 *
 * The button can be dragged, snaps to the nearest screen edge,
 * is semi-transparent, and distinguishes tap / double tap / long press.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var button: View? = null
    private var menu: View? = null
    private lateinit var buttonParams: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, buildNotification())
        showButton()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH) refreshButton()
        return START_STICKY
    }

    override fun onDestroy() {
        hideMenu()
        button?.let { runCatching { windowManager.removeView(it) } }
        button = null
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_menu)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun screenWidth(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            @Suppress("DEPRECATION")
            resources.displayMetrics.widthPixels
        }

    private fun screenHeight(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            @Suppress("DEPRECATION")
            resources.displayMetrics.heightPixels
        }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun buttonBackground(): GradientDrawable {
        // Concentric circles, drawn from scratch (no copied artwork).
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.rgb(42, 47, 58))
            setStroke(dp(2), Color.rgb(124, 196, 255))
        }
    }

    private fun showButton() {
        if (button != null) return
        val size = dp(Prefs.sizeDp(this))
        val view = View(this).apply {
            background = buttonBackground()
            alpha = Prefs.opacity(this@OverlayService) / 100f
            contentDescription = "AssistiveTouch button"
        }
        buttonParams = WindowManager.LayoutParams(
            size,
            size,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Prefs.buttonX(this@OverlayService)
            y = Prefs.buttonY(this@OverlayService)
        }
        view.setOnTouchListener(ButtonTouchListener())
        button = view
        runCatching { windowManager.addView(view, buttonParams) }
            .onFailure { stopSelf() }
    }

    private fun refreshButton() {
        val view = button ?: run { showButton(); return }
        val size = dp(Prefs.sizeDp(this))
        buttonParams.width = size
        buttonParams.height = size
        view.alpha = Prefs.opacity(this) / 100f
        runCatching { windowManager.updateViewLayout(view, buttonParams) }
    }

    private inner class ButtonTouchListener : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var downTime = 0L
        private var dragging = false
        private var longPressFired = false
        private var lastTapTime = 0L
        private var pendingSingleTap: Runnable? = null

        private val longPressRunnable = Runnable {
            if (!dragging) {
                longPressFired = true
                vibrate()
                runAction(Prefs.longPressAction(this@OverlayService))
            }
        }

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = buttonParams.x
                    startY = buttonParams.y
                    downTime = SystemClock.uptimeMillis()
                    dragging = false
                    longPressFired = false
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!dragging && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragging = true
                        handler.removeCallbacks(longPressRunnable)
                        hideMenu()
                    }
                    if (dragging) {
                        buttonParams.x = (startX + dx.toInt())
                            .coerceIn(0, maxOf(0, screenWidth() - buttonParams.width))
                        buttonParams.y = (startY + dy.toInt())
                            .coerceIn(0, maxOf(0, screenHeight() - buttonParams.height))
                        runCatching { windowManager.updateViewLayout(v, buttonParams) }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (dragging) {
                        snapToEdge(v)
                    } else if (!longPressFired &&
                        event.actionMasked == MotionEvent.ACTION_UP
                    ) {
                        onTap()
                    }
                    return true
                }
            }
            return false
        }

        private fun onTap() {
            val now = SystemClock.uptimeMillis()
            val pending = pendingSingleTap
            if (pending != null && now - lastTapTime <= DOUBLE_TAP_MS) {
                handler.removeCallbacks(pending)
                pendingSingleTap = null
                lastTapTime = 0L
                vibrate()
                runAction(Prefs.doubleTapAction(this@OverlayService))
            } else {
                lastTapTime = now
                val runnable = Runnable {
                    pendingSingleTap = null
                    vibrate()
                    runAction(Prefs.tapAction(this@OverlayService))
                }
                pendingSingleTap = runnable
                handler.postDelayed(runnable, DOUBLE_TAP_MS)
            }
        }

        private fun snapToEdge(v: View) {
            val centerX = buttonParams.x + buttonParams.width / 2
            buttonParams.x = if (centerX < screenWidth() / 2) {
                0
            } else {
                maxOf(0, screenWidth() - buttonParams.width)
            }
            buttonParams.y = buttonParams.y
                .coerceIn(0, maxOf(0, screenHeight() - buttonParams.height))
            runCatching { windowManager.updateViewLayout(v, buttonParams) }
            Prefs.setButtonPosition(this@OverlayService, buttonParams.x, buttonParams.y)
        }
    }

    private fun vibrate() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(20)
                }
            }
        } catch (_: Exception) {
            // Vibration is best-effort.
        }
    }

    private fun runAction(action: Action) {
        when (action) {
            Action.NONE -> Unit
            Action.MENU -> toggleMenu()
            Action.GESTURES -> showGestureMenu()
            else -> {
                hideMenu()
                val service = AssistService.instance
                if (service == null) {
                    Toast.makeText(
                        this,
                        "Enable the AssistiveTouch accessibility service first",
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else if (!service.perform(action)) {
                    Toast.makeText(
                        this,
                        "Action not available on this Android version",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun toggleMenu() {
        if (menu != null) hideMenu() else showMenu(Prefs.menuItems(this).map { it.label to it })
    }

    private fun showGestureMenu() {
        hideMenu()
        showPanel(Gesture.entries.map { it.label }) { index ->
            val gesture = Gesture.entries[index]
            hideMenu()
            // Let the panel disappear before dispatching the gesture.
            handler.postDelayed({
                val service = AssistService.instance
                if (service == null) {
                    Toast.makeText(
                        this,
                        "Enable the AssistiveTouch accessibility service first",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    service.performGesture(gesture)
                }
            }, 250)
        }
    }

    private fun showMenu(items: List<Pair<String, Action>>) {
        showPanel(items.map { it.first }) { index ->
            runAction(items[index].second)
        }
    }

    private fun iconFor(action: Action): Int = when (action) {
        Action.MENU -> R.drawable.ic_menu
        Action.HOME -> R.drawable.ic_home
        Action.BACK -> R.drawable.ic_back
        Action.RECENTS -> R.drawable.ic_recents
        Action.NOTIFICATIONS -> R.drawable.ic_notifications
        Action.QUICK_SETTINGS -> R.drawable.ic_quick_settings
        Action.SCREENSHOT -> R.drawable.ic_screenshot
        Action.VOLUME_UP -> R.drawable.ic_volume_up
        Action.VOLUME_DOWN -> R.drawable.ic_volume_down
        Action.LOCK -> R.drawable.ic_lock
        Action.POWER -> R.drawable.ic_power
        Action.GESTURES -> R.drawable.ic_gestures
        Action.NONE -> R.drawable.ic_none
    }

    private fun showPanel(labels: List<String>, onPick: (Int) -> Unit) {
        hideMenu()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.argb(235, 24, 27, 34))
                setStroke(dp(1), Color.rgb(58, 65, 80))
            }
        }
        val grid = GridLayout(this).apply {
            columnCount = 3
        }
        val actions = Prefs.menuItems(this)
        labels.forEachIndexed { index, label ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
                isClickable = true
                setOnClickListener { onPick(index) }
            }
            val icon = ImageView(this).apply {
                val action = actions.getOrNull(index)
                setImageResource(
                    if (label in Gesture.entries.map { it.label }) {
                        R.drawable.ic_gestures
                    } else if (action != null) {
                        iconFor(action)
                    } else {
                        R.drawable.ic_menu
                    }
                )
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            }
            val text = TextView(this).apply {
                this.text = label
                setTextColor(Color.rgb(242, 244, 248))
                textSize = 12f
                gravity = Gravity.CENTER
            }
            cell.addView(icon)
            cell.addView(text)
            cell.layoutParams = GridLayout.LayoutParams().apply {
                width = dp(92)
                height = GridLayout.LayoutParams.WRAP_CONTENT
            }
            grid.addView(cell)
        }
        panel.addView(ScrollView(this).apply { addView(grid) })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        menu = panel
        runCatching { windowManager.addView(panel, params) }
            .onFailure { menu = null }
    }

    private fun hideMenu() {
        menu?.let { runCatching { windowManager.removeView(it) } }
        menu = null
    }

    companion object {
        private const val CHANNEL_ID = "assistivetouch"
        private const val NOTIFICATION_ID = 1
        private const val LONG_PRESS_MS = 500L
        private const val DOUBLE_TAP_MS = 280L
        const val ACTION_REFRESH = "io.github.yumedebug.assistivetouch.REFRESH"

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        fun refresh(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
                .setAction(ACTION_REFRESH)
            runCatching { context.startService(intent) }
        }
    }
}
