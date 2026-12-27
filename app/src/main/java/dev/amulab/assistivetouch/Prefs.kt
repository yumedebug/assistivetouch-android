package dev.amulab.assistivetouch

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("assistivetouch", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean(KEY_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_ENABLED, value).apply()

    var buttonSizeDp: Int
        get() = sp.getInt(KEY_SIZE, 56).coerceIn(36, 96)
        set(value) = sp.edit().putInt(KEY_SIZE, value.coerceIn(36, 96)).apply()

    /** 20..100 percent. */
    var opacityPercent: Int
        get() = sp.getInt(KEY_OPACITY, 90).coerceIn(20, 100)
        set(value) = sp.edit().putInt(KEY_OPACITY, value.coerceIn(20, 100)).apply()

    /** Opacity after a few seconds without touch. 10..100 percent. */
    var idleOpacityPercent: Int
        get() = sp.getInt(KEY_IDLE_OPACITY, 40).coerceIn(10, 100)
        set(value) = sp.edit().putInt(KEY_IDLE_OPACITY, value.coerceIn(10, 100)).apply()

    var snapToEdge: Boolean
        get() = sp.getBoolean(KEY_SNAP, true)
        set(value) = sp.edit().putBoolean(KEY_SNAP, value).apply()

    var vibrate: Boolean
        get() = sp.getBoolean(KEY_VIBRATE, true)
        set(value) = sp.edit().putBoolean(KEY_VIBRATE, value).apply()

    var positionX: Int
        get() = sp.getInt(KEY_X, -1)
        set(value) = sp.edit().putInt(KEY_X, value).apply()

    var positionY: Int
        get() = sp.getInt(KEY_Y, -1)
        set(value) = sp.edit().putInt(KEY_Y, value).apply()

    var singleTapAction: Action
        get() = Action.fromName(sp.getString(KEY_SINGLE, null), Action.MENU)
        set(value) = sp.edit().putString(KEY_SINGLE, value.name).apply()

    var doubleTapAction: Action
        get() = Action.fromName(sp.getString(KEY_DOUBLE, null), Action.HOME)
        set(value) = sp.edit().putString(KEY_DOUBLE, value.name).apply()

    var longPressAction: Action
        get() = Action.fromName(sp.getString(KEY_LONG, null), Action.LOCK_SCREEN)
        set(value) = sp.edit().putString(KEY_LONG, value.name).apply()

    /** Gesture id used when an action is CUSTOM_GESTURE. */
    var tapGestureId: String?
        get() = sp.getString(KEY_TAP_GESTURE, null)
        set(value) = sp.edit().putString(KEY_TAP_GESTURE, value).apply()

    /** Ordered, enabled menu actions. Stored as comma-separated enum names. */
    var menuItems: List<Action>
        get() {
            val raw = sp.getString(KEY_MENU, null) ?: return defaultMenu()
            val parsed = raw.split(",").mapNotNull { name ->
                Action.entries.firstOrNull { it.name == name && it in Action.menuActions }
            }.distinct()
            return parsed.ifEmpty { defaultMenu() }
        }
        set(value) {
            val cleaned = value.filter { it in Action.menuActions }.distinct()
            sp.edit().putString(KEY_MENU, cleaned.joinToString(",") { it.name }).apply()
        }

    var customGestures: List<CustomGesture>
        get() {
            val raw = sp.getString(KEY_GESTURES, null) ?: return CustomGesture.defaults()
            val parsed = raw.lines().mapNotNull { CustomGesture.parse(it) }
            return parsed.ifEmpty { CustomGesture.defaults() }
        }
        set(value) {
            sp.edit().putString(KEY_GESTURES, value.joinToString("\n") { it.serialize() }).apply()
        }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun defaultMenu(): List<Action> = listOf(
        Action.HOME, Action.BACK, Action.RECENTS, Action.NOTIFICATIONS,
        Action.QUICK_SETTINGS, Action.SCREENSHOT, Action.VOLUME_UP,
        Action.VOLUME_DOWN, Action.LOCK_SCREEN, Action.POWER_MENU
    )

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val KEY_SIZE = "button_size_dp"
        private const val KEY_OPACITY = "opacity"
        private const val KEY_IDLE_OPACITY = "idle_opacity"
        private const val KEY_SNAP = "snap_to_edge"
        private const val KEY_VIBRATE = "vibrate"
        private const val KEY_X = "position_x"
        private const val KEY_Y = "position_y"
        private const val KEY_SINGLE = "single_tap_action"
        private const val KEY_DOUBLE = "double_tap_action"
        private const val KEY_LONG = "long_press_action"
        private const val KEY_TAP_GESTURE = "tap_gesture_id"
        private const val KEY_MENU = "menu_items"
        private const val KEY_GESTURES = "custom_gestures"
    }
}
