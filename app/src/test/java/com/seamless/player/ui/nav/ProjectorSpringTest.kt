package com.seamless.player.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectorSpringTest {
    private fun emitter() = Spring(.439f, .664f, .3f, 6f).apply { target = 600f }

    @Test fun cinemaPanTracksTheSameCurveAtDifferentFrameRates() {
        val slow = emitter()
        val fast = emitter()
        repeat(60) {
            slow.step(1f / 60)
            repeat(2) { fast.step(1f / 120) }
            assertEquals(slow.value, fast.value, .35f)
        }
        assertTrue(slow.atRest && fast.atRest)
        assertEquals(600f, fast.value, 0f)
    }

    @Test fun retargetingInFlightPreservesMomentumAndSettlesAtNewTab() {
        val spring = emitter()
        repeat(5) { spring.step(1f / 60) }
        val position = spring.value
        val velocity = spring.velocity
        spring.target = 0f
        assertEquals(position, spring.value, 0f)
        assertEquals(velocity, spring.velocity, 0f)
        repeat(120) { spring.step(1f / 120) }
        assertTrue(spring.atRest)
        assertEquals(0f, spring.value, 0f)
    }
}
