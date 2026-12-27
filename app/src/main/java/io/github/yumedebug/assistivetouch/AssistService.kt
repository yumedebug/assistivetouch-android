package io.github.yumedebug.assistivetouch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.media.AudioManager
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.WindowManager
import kotlin.math.max
import kotlin.math.min

/**
 * Performs system actions and custom gestures.
 *
 * Privacy: this service never reads window content
 * (canRetrieveWindowContent=false), collects nothing, and has no
 * network access. It only reacts to taps on the floating button.
 */
class AssistService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally ignored: actions are user-triggered only.
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** Returns true when the action was dispatched. */
    fun perform(action: Action): Boolean {
        return when (action) {
            Action.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            Action.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            Action.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            Action.QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            Action.SCREENSHOT ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                } else false
            Action.LOCK ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                } else false
            Action.POWER -> performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            Action.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            Action.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            Action.MENU, Action.GESTURES, Action.NONE -> false
        }
    }

    private fun adjustVolume(direction: Int): Boolean {
        val audio = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        return true
    }

    private fun screenSize(): Pair<Float, Float> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().toFloat() to bounds.height().toFloat()
        } else {
            @Suppress("DEPRECATION")
            val metrics = resources.displayMetrics
            metrics.widthPixels.toFloat() to metrics.heightPixels.toFloat()
        }
    }

    private fun stroke(
        points: List<Pair<Float, Float>>,
        startMs: Long,
        durationMs: Long
    ): GestureDescription.StrokeDescription {
        val path = Path()
        path.moveTo(points.first().first, points.first().second)
        for ((x, y) in points.drop(1)) path.lineTo(x, y)
        return GestureDescription.StrokeDescription(path, startMs, durationMs)
    }

    /** Executes a gesture at the center of the screen. */
    fun performGesture(gesture: Gesture): Boolean {
        val (w, h) = screenSize()
        val cx = w / 2f
        val cy = h / 2f
        val dx = min(w, h) * 0.30f
        val dy = min(w, h) * 0.30f
        val builder = GestureDescription.Builder()
        when (gesture) {
            Gesture.TAP ->
                builder.addStroke(stroke(listOf(cx to cy), 0, 60))
            Gesture.DOUBLE_TAP -> {
                builder.addStroke(stroke(listOf(cx to cy), 0, 60))
                builder.addStroke(stroke(listOf(cx to cy), 160, 60))
            }
            Gesture.LONG_PRESS ->
                builder.addStroke(stroke(listOf(cx to cy), 0, 650))
            Gesture.SWIPE_UP ->
                builder.addStroke(stroke(listOf(cx to cy + dy, cx to max(0f, cy - dy)), 0, 280))
            Gesture.SWIPE_DOWN ->
                builder.addStroke(stroke(listOf(cx to max(0f, cy - dy), cx to cy + dy), 0, 280))
            Gesture.SWIPE_LEFT ->
                builder.addStroke(stroke(listOf(cx + dx to cy, max(0f, cx - dx) to cy), 0, 280))
            Gesture.SWIPE_RIGHT ->
                builder.addStroke(stroke(listOf(max(0f, cx - dx) to cy, cx + dx to cy), 0, 280))
            Gesture.PINCH_IN -> {
                builder.addStroke(stroke(listOf(cx - dx to cy, cx - dx * 0.25f to cy), 0, 350))
                builder.addStroke(stroke(listOf(cx + dx to cy, cx + dx * 0.25f to cy), 0, 350))
            }
            Gesture.PINCH_OUT -> {
                builder.addStroke(stroke(listOf(cx - dx * 0.25f to cy, cx - dx to cy), 0, 350))
                builder.addStroke(stroke(listOf(cx + dx * 0.25f to cy, cx + dx to cy), 0, 350))
            }
        }
        return dispatchGesture(builder.build(), null, null)
    }

    companion object {
        @Volatile
        var instance: AssistService? = null
            private set

        fun isEnabled(): Boolean = instance != null
    }
}
