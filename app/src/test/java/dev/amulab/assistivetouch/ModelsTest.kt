package dev.amulab.assistivetouch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {

    @Test
    fun customGestureRoundTrip() {
        val gesture = CustomGesture(
            "g1", "テスト", GestureType.SWIPE, 100, 900, 100, 200, 300
        )
        assertEquals(gesture, CustomGesture.parse(gesture.serialize()))
    }

    @Test
    fun customGestureParseRejectsBrokenInput() {
        assertNull(CustomGesture.parse("broken"))
        assertNull(CustomGesture.parse("a|b|TAP|x|y|z|w|100"))
    }

    @Test
    fun customGestureParseClampsValues() {
        val parsed = CustomGesture.parse("g|name|PINCH_OUT|-5|2000|500|500|99999")
        assertEquals(0, parsed?.startX)
        assertEquals(1000, parsed?.startY)
        assertEquals(5000L, parsed?.durationMs)
    }

    @Test
    fun swipeStrokeUsesNormalizedCoordinates() {
        val gesture = CustomGesture("g", "swipe", GestureType.SWIPE, 500, 800, 500, 300, 250)
        val strokes = GestureGeometry.strokes(gesture, 1000, 2000)
        assertEquals(1, strokes.size)
        assertEquals(500f, strokes[0].first().x)
        assertEquals(1600f, strokes[0].first().y)
        assertEquals(600f, strokes[0].last().y)
    }

    @Test
    fun pinchOutHasTwoOppositeStrokes() {
        val gesture = CustomGesture("g", "pinch", GestureType.PINCH_OUT, 500, 500, 800, 500, 350)
        val strokes = GestureGeometry.strokes(gesture, 1000, 1000)
        assertEquals(2, strokes.size)
        assertTrue(strokes[0].last().x < strokes[0].first().x)
        assertTrue(strokes[1].last().x > strokes[1].first().x)
    }

    @Test
    fun pinchInMovesTowardCenter() {
        val gesture = CustomGesture("g", "pinch", GestureType.PINCH_IN, 500, 500, 800, 500, 350)
        val strokes = GestureGeometry.strokes(gesture, 1000, 1000)
        assertTrue(strokes[0].last().x > strokes[0].first().x)
        assertTrue(strokes[1].last().x < strokes[1].first().x)
    }

    @Test
    fun menuActionsExcludeNoneAndMenu() {
        assertTrue(Action.NONE !in Action.menuActions)
        assertTrue(Action.MENU !in Action.menuActions)
        assertTrue(Action.HOME in Action.menuActions)
        assertTrue(Action.CUSTOM_GESTURE in Action.menuActions)
    }
}
