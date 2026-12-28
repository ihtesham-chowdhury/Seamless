package com.seamless.player.ui.player

internal object DismissMotion {
    fun shouldClose(distance: Float, height: Int, velocity: Float, touchSlop: Int): Boolean =
        distance > height * 0.10f || (velocity > 1400f && distance > touchSlop * 2)

    // Limiting the initial derivative keeps the curve monotonic even on a hard flick.
    fun exitFraction(t: Float, slope: Float): Float =
        t * t * (3 - 2 * t) + slope.coerceIn(0f, 3f) * t * (1 - t) * (1 - t)
}
