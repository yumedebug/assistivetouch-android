package io.github.yumedebug.assistivetouch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionTest {
    @Test
    fun fromNameFallsBackOnUnknown() {
        assertEquals(Action.MENU, Action.fromName(null, Action.MENU))
        assertEquals(Action.HOME, Action.fromName("nope", Action.HOME))
        assertEquals(Action.BACK, Action.fromName("BACK", Action.HOME))
    }

    @Test
    fun defaultMenuCoversRequiredActions() {
        val required = listOf(
            Action.HOME, Action.BACK, Action.RECENTS,
            Action.NOTIFICATIONS, Action.QUICK_SETTINGS,
            Action.SCREENSHOT, Action.VOLUME_UP, Action.VOLUME_DOWN,
            Action.LOCK, Action.POWER, Action.GESTURES
        )
        assertTrue(Action.DEFAULT_MENU.containsAll(required))
    }

    @Test
    fun gesturesCoverRequiredKinds() {
        assertEquals(9, Gesture.entries.size)
    }
}
