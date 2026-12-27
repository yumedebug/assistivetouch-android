package io.github.yumedebug.assistivetouch

import android.content.Context
import android.content.SharedPreferences

/** All user settings. Stored locally only; nothing leaves the device. */
object Prefs {
    private const val NAME = "assistivetouch"

    fun of(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Floating button opacity, 20..100 percent. */
    fun opacity(context: Context): Int = of(context).getInt("opacity", 70)

    fun setOpacity(context: Context, value: Int) {
        of(context).edit().putInt("opacity", value.coerceIn(20, 100)).apply()
    }

    /** Floating button size in dp, 40..80. */
    fun sizeDp(context: Context): Int = of(context).getInt("size_dp", 56)

    fun setSizeDp(context: Context, value: Int) {
        of(context).edit().putInt("size_dp", value.coerceIn(40, 80)).apply()
    }

    fun tapAction(context: Context): Action =
        Action.fromName(of(context).getString("tap_action", null), Action.MENU)

    fun doubleTapAction(context: Context): Action =
        Action.fromName(of(context).getString("double_tap_action", null), Action.HOME)

    fun longPressAction(context: Context): Action =
        Action.fromName(of(context).getString("long_press_action", null), Action.LOCK)

    fun setTapAction(context: Context, action: Action) =
        of(context).edit().putString("tap_action", action.name).apply()

    fun setDoubleTapAction(context: Context, action: Action) =
        of(context).edit().putString("double_tap_action", action.name).apply()

    fun setLongPressAction(context: Context, action: Action) =
        of(context).edit().putString("long_press_action", action.name).apply()

    /** Menu items the user kept enabled, in display order. */
    fun menuItems(context: Context): List<Action> {
        val raw = of(context).getString("menu_items", null)
        if (raw.isNullOrBlank()) return Action.DEFAULT_MENU
        val parsed = raw.split(",").mapNotNull { name ->
            Action.entries.firstOrNull { it.name == name }
        }
        return parsed.ifEmpty { Action.DEFAULT_MENU }
    }

    fun setMenuItems(context: Context, items: List<Action>) {
        of(context).edit()
            .putString("menu_items", items.joinToString(",") { it.name })
            .apply()
    }

    fun buttonX(context: Context): Int = of(context).getInt("button_x", 0)
    fun buttonY(context: Context): Int = of(context).getInt("button_y", 300)

    fun setButtonPosition(context: Context, x: Int, y: Int) {
        of(context).edit().putInt("button_x", x).putInt("button_y", y).apply()
    }
}
