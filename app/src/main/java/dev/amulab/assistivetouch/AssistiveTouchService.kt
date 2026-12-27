package dev.amulab.assistivetouch

import io.github.yumedebug.assistivetouch.R

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class AssistiveTouchService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var prefs: Prefs
    private lateinit var windowManager: WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var buttonView: FloatingButtonView? = null
    private var buttonParams: WindowManager.LayoutParams? = null
    private var menuView: View? = null

    private val idleRunnable = Runnable { applyOpacity(idle = true) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        prefs = Prefs(this)
        windowManager = getSystemService(WindowManager::class.java)
        prefs.registerListener(this)
        refreshOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen content is never read. The event subscription only keeps
        // the service configuration minimal and explicit.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        hideMenu()
        removeButton()
        if (::prefs.isInitialized) prefs.unregisterListener(this)
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        handler.post { refreshOverlay() }
    }

    fun refreshOverlay() {
        if (!::prefs.isInitialized) return
        if (!prefs.enabled || !Settings.canDrawOverlays(this)) {
            hideMenu()
            removeButton()
            return
        }
        if (buttonView == null) {
            showButton()
        } else {
            updateButtonLayout()
        }
        applyOpacity(idle = false)
        scheduleIdleFade()
    }

    // -- Floating button ----------------------------------------------------

    private fun showButton() {
        val sizePx = dp(prefs.buttonSizeDp)
        val view = FloatingButtonView(this)
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val metrics = displayMetrics()
            x = if (prefs.positionX >= 0) prefs.positionX else metrics.widthPixels - sizePx - dp(8)
            y = if (prefs.positionY >= 0) prefs.positionY else metrics.heightPixels / 3
        }
        view.setOnTouchListener(ButtonTouchListener(params))
        buttonView = view
        buttonParams = params
        try {
            windowManager.addView(view, params)
        } catch (_: RuntimeException) {
            buttonView = null
            buttonParams = null
        }
    }

    private fun updateButtonLayout() {
        val view = buttonView ?: return
        val params = buttonParams ?: return
        val sizePx = dp(prefs.buttonSizeDp)
        params.width = sizePx
        params.height = sizePx
        clampToScreen(params)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: RuntimeException) {
            // The window may have been removed by the system.
        }
        view.invalidate()
    }

    private fun removeButton() {
        handler.removeCallbacks(idleRunnable)
        buttonView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: RuntimeException) {
            }
        }
        buttonView = null
        buttonParams = null
    }

    private fun clampToScreen(params: WindowManager.LayoutParams) {
        val metrics = displayMetrics()
        params.x = params.x.coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
    }

    private fun applyOpacity(idle: Boolean) {
        val percent = if (idle) prefs.idleOpacityPercent else prefs.opacityPercent
        buttonView?.alpha = percent / 100f
    }

    private fun scheduleIdleFade() {
        handler.removeCallbacks(idleRunnable)
        handler.postDelayed(idleRunnable, 3000)
    }

    private inner class ButtonTouchListener(
        private val params: WindowManager.LayoutParams
    ) : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var longPressed = false
        private var lastTapAt = 0L
        private val longPressRunnable = Runnable {
            longPressed = true
            vibrate()
            runAction(prefs.longPressAction)
        }

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    hideMenu()
                    applyOpacity(idle = false)
                    handler.removeCallbacks(idleRunnable)
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    longPressed = false
                    handler.postDelayed(longPressRunnable, 500)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragging = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                    if (dragging) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        clampToScreen(params)
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: RuntimeException) {
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    scheduleIdleFade()
                    if (dragging) {
                        if (prefs.snapToEdge) snapToEdge(params)
                        clampToScreen(params)
                        prefs.positionX = params.x
                        prefs.positionY = params.y
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: RuntimeException) {
                        }
                    } else if (!longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapAt < 300) {
                            lastTapAt = 0
                            vibrate()
                            runAction(prefs.doubleTapAction)
                        } else {
                            lastTapAt = now
                            handler.postDelayed({
                                if (lastTapAt == now) {
                                    vibrate()
                                    runAction(prefs.singleTapAction)
                                }
                            }, 300)
                        }
                    }
                    return true
                }
            }
            return false
        }

        private fun snapToEdge(params: WindowManager.LayoutParams) {
            val metrics = displayMetrics()
            val center = params.x + params.width / 2
            params.x = if (center < metrics.widthPixels / 2) {
                dp(4)
            } else {
                metrics.widthPixels - params.width - dp(4)
            }
        }
    }

    /** Original concentric-circle button drawn with vector shapes. */
    private class FloatingButtonView(context: Context) : View(context) {
        private val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 32, 32, 36)
            style = Paint.Style.FILL
        }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 220, 220, 225)
            style = Paint.Style.STROKE
        }
        private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 127, 200, 248)
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(width, height) / 2f
            canvas.drawCircle(cx, cy, radius * 0.96f, outer)
            ring.strokeWidth = radius * 0.10f
            canvas.drawCircle(cx, cy, radius * 0.72f, ring)
            ring.strokeWidth = radius * 0.08f
            canvas.drawCircle(cx, cy, radius * 0.48f, ring)
            canvas.drawCircle(cx, cy, radius * 0.24f, core)
        }
    }

    // -- Menu ---------------------------------------------------------------

    private fun toggleMenu() {
        if (menuView != null) hideMenu() else showMenu()
    }

    private fun showMenu() {
        if (!Settings.canDrawOverlays(this)) return
        val items = prefs.menuItems
        val columns = when {
            items.size <= 4 -> 2
            items.size <= 9 -> 3
            else -> 4
        }
        val grid = GridLayout(this).apply {
            columnCount = columns
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.argb(242, 28, 28, 32))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
        }
        for (action in items) {
            grid.addView(menuItem(action))
        }
        // Custom gestures get their own entries so each one is reachable.
        for (gesture in prefs.customGestures) {
            grid.addView(gestureItem(gesture))
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        grid.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                hideMenu()
                true
            } else {
                false
            }
        }
        menuView = grid
        try {
            windowManager.addView(grid, params)
        } catch (_: RuntimeException) {
            menuView = null
        }
    }

    private fun menuItem(action: Action): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            setOnClickListener {
                hideMenu()
                runAction(action)
            }
        }
        cell.addView(ImageView(this).apply {
            setImageResource(action.iconRes)
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
        })
        cell.addView(TextView(this).apply {
            text = action.label
            setTextColor(Color.rgb(242, 242, 242))
            textSize = 11f
            gravity = Gravity.CENTER
        })
        cell.layoutParams = GridLayout.LayoutParams().apply {
            width = dp(76)
            height = dp(76)
        }
        return cell
    }

    private fun gestureItem(gesture: CustomGesture): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            setOnClickListener {
                hideMenu()
                handler.postDelayed({ dispatchCustomGesture(gesture) }, 150)
            }
        }
        cell.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_gesture)
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
        })
        cell.addView(TextView(this).apply {
            text = gesture.name
            setTextColor(Color.rgb(242, 242, 242))
            textSize = 11f
            gravity = Gravity.CENTER
            maxLines = 1
        })
        cell.layoutParams = GridLayout.LayoutParams().apply {
            width = dp(76)
            height = dp(76)
        }
        return cell
    }

    private fun hideMenu() {
        menuView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: RuntimeException) {
            }
        }
        menuView = null
    }

    // -- Actions ------------------------------------------------------------

    fun runAction(action: Action) {
        when (action) {
            Action.NONE -> Unit
            Action.MENU -> toggleMenu()
            Action.HOME -> global(GLOBAL_ACTION_HOME)
            Action.BACK -> global(GLOBAL_ACTION_BACK)
            Action.RECENTS -> global(GLOBAL_ACTION_RECENTS)
            Action.NOTIFICATIONS -> global(GLOBAL_ACTION_NOTIFICATIONS)
            Action.QUICK_SETTINGS -> global(GLOBAL_ACTION_QUICK_SETTINGS)
            Action.SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    global(GLOBAL_ACTION_TAKE_SCREENSHOT)
                } else {
                    toast("スクリーンショットはAndroid 9以降で使えます")
                }
            }
            Action.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            Action.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            Action.VOLUME_PANEL -> adjustVolume(AudioManager.ADJUST_SAME)
            Action.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    global(GLOBAL_ACTION_LOCK_SCREEN)
                } else {
                    global(GLOBAL_ACTION_POWER_DIALOG)
                }
            }
            Action.POWER_MENU -> global(GLOBAL_ACTION_POWER_DIALOG)
            Action.CUSTOM_GESTURE -> {
                val gestures = prefs.customGestures
                val gesture = gestures.firstOrNull { it.id == prefs.tapGestureId }
                    ?: gestures.firstOrNull()
                if (gesture != null) {
                    handler.postDelayed({ dispatchCustomGesture(gesture) }, 150)
                }
            }
        }
    }

    private fun global(action: Int) {
        if (!performGlobalAction(action)) {
            toast("この操作は実行できませんでした")
        }
    }

    private fun adjustVolume(direction: Int) {
        val audio = getSystemService(AudioManager::class.java)
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
    }

    fun dispatchCustomGesture(gesture: CustomGesture) {
        val metrics = displayMetrics()
        val strokes = GestureGeometry.strokes(gesture, metrics.widthPixels, metrics.heightPixels)
        val duration = gesture.durationMs
        val builder = GestureDescription.Builder()
        for (stroke in strokes) {
            val path = Path()
            path.moveTo(stroke.first().x, stroke.first().y)
            for (point in stroke.drop(1)) {
                path.lineTo(point.x, point.y)
            }
            builder.addStroke(GestureDescription.StrokeDescription(path, 0, duration))
        }
        val dispatched = dispatchGesture(builder.build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (gesture.type == GestureType.DOUBLE_TAP) {
                    handler.postDelayed({ dispatchCustomGesture(gesture.copy(type = GestureType.TAP)) }, 80)
                }
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                toast("ジェスチャがキャンセルされました")
            }
        }, handler)
        if (!dispatched) toast("ジェスチャを実行できませんでした")
    }

    private fun vibrate() {
        if (!prefs.vibrate) return
        val vibrator = getSystemService(Vibrator::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(20)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun displayMetrics(): DisplayMetrics {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    companion object {
        @Volatile
        var instance: AssistiveTouchService? = null
            private set
    }
}
