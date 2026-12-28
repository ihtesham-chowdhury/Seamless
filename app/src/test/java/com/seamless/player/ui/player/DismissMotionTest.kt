package com.seamless.player.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DismissMotionTest {
    @Test fun exitNeverReversesOrOvershoots() {
        for (slope in listOf(-3f, 0f, 0.5f, 1f, 2f, 3f, 20f)) {
            var previous = DismissMotion.exitFraction(0f, slope)
            assertEquals(0f, previous, 0f)
            for (frame in 1..120) {
                val current = DismissMotion.exitFraction(frame / 120f, slope)
                assertTrue(current in previous..1f)
                previous = current
            }
            assertEquals(1f, previous, 0f)
        }
    }

    @Test fun distanceOrIntentionalDownwardFling() {
        assertTrue(DismissMotion.shouldClose(225f, 2246, 0f, 10))
        assertFalse(DismissMotion.shouldClose(224f, 2246, 0f, 10))
        assertTrue(DismissMotion.shouldClose(60f, 2246, 1500f, 10))
        assertFalse(DismissMotion.shouldClose(60f, 2246, -1500f, 10))
        assertFalse(DismissMotion.shouldClose(15f, 2246, 5000f, 10))
    }
}
