package dev.amulab.assistivetouch

import io.github.yumedebug.assistivetouch.R

enum class Action(val label: String, val iconRes: Int) {
    NONE("なし", R.drawable.ic_none),
    MENU("メニュー", R.drawable.ic_menu),
    HOME("ホーム", R.drawable.ic_home),
    BACK("戻る", R.drawable.ic_back),
    RECENTS("最近のアプリ", R.drawable.ic_recents),
    NOTIFICATIONS("通知", R.drawable.ic_notifications),
    QUICK_SETTINGS("クイック設定", R.drawable.ic_quick_settings),
    SCREENSHOT("スクリーンショット", R.drawable.ic_screenshot),
    VOLUME_UP("音量を上げる", R.drawable.ic_volume_up),
    VOLUME_DOWN("音量を下げる", R.drawable.ic_volume_down),
    VOLUME_PANEL("音量パネル", R.drawable.ic_volume_up),
    LOCK_SCREEN("画面ロック", R.drawable.ic_lock),
    POWER_MENU("電源メニュー", R.drawable.ic_power),
    CUSTOM_GESTURE("カスタムジェスチャ", R.drawable.ic_gesture);

    companion object {
        fun fromName(name: String?, fallback: Action): Action =
            entries.firstOrNull { it.name == name } ?: fallback

        /** Actions that can appear as menu items. */
        val menuActions: List<Action> = listOf(
            HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, SCREENSHOT,
            VOLUME_UP, VOLUME_DOWN, VOLUME_PANEL, LOCK_SCREEN, POWER_MENU,
            CUSTOM_GESTURE
        )
    }
}

enum class GestureType(val label: String) {
    TAP("タップ"),
    DOUBLE_TAP("ダブルタップ"),
    LONG_PRESS("長押し"),
    SWIPE("スワイプ"),
    PINCH_IN("ピンチイン"),
    PINCH_OUT("ピンチアウト");

    companion object {
        fun fromName(name: String?): GestureType =
            entries.firstOrNull { it.name == name } ?: TAP
    }
}

/**
 * A user-defined gesture. Coordinates are normalized to 0..1000 of the
 * screen width/height so the same gesture works after rotation or on a
 * different display size.
 */
data class CustomGesture(
    val id: String,
    val name: String,
    val type: GestureType,
    val startX: Int,
    val startY: Int,
    val endX: Int,
    val endY: Int,
    val durationMs: Long
) {
    fun serialize(): String =
        listOf(id, name.replace("|", " "), type.name, startX, startY, endX, endY, durationMs)
            .joinToString("|")

    companion object {
        fun parse(line: String): CustomGesture? {
            val parts = line.split("|")
            if (parts.size != 8) return null
            return try {
                CustomGesture(
                    id = parts[0],
                    name = parts[1].ifBlank { "ジェスチャ" },
                    type = GestureType.fromName(parts[2]),
                    startX = parts[3].toInt().coerceIn(0, 1000),
                    startY = parts[4].toInt().coerceIn(0, 1000),
                    endX = parts[5].toInt().coerceIn(0, 1000),
                    endY = parts[6].toInt().coerceIn(0, 1000),
                    durationMs = parts[7].toLong().coerceIn(50, 5000)
                )
            } catch (_: NumberFormatException) {
                null
            }
        }

        fun defaults(): List<CustomGesture> = listOf(
            CustomGesture("g-tap-center", "中央タップ", GestureType.TAP, 500, 500, 500, 500, 80),
            CustomGesture("g-swipe-up", "上スワイプ", GestureType.SWIPE, 500, 800, 500, 300, 250),
            CustomGesture("g-pinch-out", "ピンチアウト", GestureType.PINCH_OUT, 500, 500, 800, 500, 350)
        )
    }
}

/** Pure geometry for gesture strokes, kept separate so it is unit-testable. */
object GestureGeometry {
    data class Point(val x: Float, val y: Float)

    fun point(normalizedX: Int, normalizedY: Int, width: Int, height: Int): Point =
        Point(
            normalizedX.coerceIn(0, 1000) / 1000f * width,
            normalizedY.coerceIn(0, 1000) / 1000f * height
        )

    /**
     * Returns the strokes for a gesture as lists of points. Pinch gestures
     * return two strokes that must be dispatched simultaneously; the others
     * return one stroke.
     */
    fun strokes(gesture: CustomGesture, width: Int, height: Int): List<List<Point>> {
        val start = point(gesture.startX, gesture.startY, width, height)
        val end = point(gesture.endX, gesture.endY, width, height)
        return when (gesture.type) {
            GestureType.TAP, GestureType.DOUBLE_TAP, GestureType.LONG_PRESS ->
                listOf(listOf(start, start))
            GestureType.SWIPE -> listOf(listOf(start, end))
            GestureType.PINCH_IN, GestureType.PINCH_OUT -> {
                val center = start
                val radius = kotlin.math.max(
                    kotlin.math.abs(end.x - start.x),
                    kotlin.math.abs(end.y - start.y)
                ).coerceAtLeast(width * 0.08f)
                val near = radius * 0.25f
                val far = radius
                if (gesture.type == GestureType.PINCH_OUT) {
                    listOf(
                        listOf(Point(center.x - near, center.y), Point(center.x - far, center.y)),
                        listOf(Point(center.x + near, center.y), Point(center.x + far, center.y))
                    )
                } else {
                    listOf(
                        listOf(Point(center.x - far, center.y), Point(center.x - near, center.y)),
                        listOf(Point(center.x + far, center.y), Point(center.x + near, center.y))
                    )
                }
            }
        }
    }
}
