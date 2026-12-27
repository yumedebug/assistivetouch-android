package io.github.yumedebug.assistivetouch

/** Everything the floating button or the menu can do. */
enum class Action(val label: String) {
    MENU("Menu"),
    HOME("Home"),
    BACK("Back"),
    RECENTS("Recent apps"),
    NOTIFICATIONS("Notifications"),
    QUICK_SETTINGS("Quick settings"),
    SCREENSHOT("Screenshot"),
    VOLUME_UP("Volume up"),
    VOLUME_DOWN("Volume down"),
    LOCK("Lock screen"),
    POWER("Power menu"),
    GESTURES("Gestures"),
    NONE("None");

    companion object {
        val DEFAULT_MENU: List<Action> = listOf(
            HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS,
            SCREENSHOT, VOLUME_UP, VOLUME_DOWN, LOCK, POWER, GESTURES
        )

        /** Actions assignable to tap / double tap / long press. */
        val ASSIGNABLE: List<Action> = listOf(
            MENU, HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS,
            SCREENSHOT, VOLUME_UP, VOLUME_DOWN, LOCK, POWER, NONE
        )

        fun fromName(name: String?, fallback: Action): Action =
            entries.firstOrNull { it.name == name } ?: fallback
    }
}

/** Custom gestures executed through AccessibilityService.dispatchGesture. */
enum class Gesture(val label: String) {
    TAP("Tap"),
    DOUBLE_TAP("Double tap"),
    LONG_PRESS("Long press"),
    SWIPE_UP("Swipe up"),
    SWIPE_DOWN("Swipe down"),
    SWIPE_LEFT("Swipe left"),
    SWIPE_RIGHT("Swipe right"),
    PINCH_IN("Pinch in"),
    PINCH_OUT("Pinch out")
}
