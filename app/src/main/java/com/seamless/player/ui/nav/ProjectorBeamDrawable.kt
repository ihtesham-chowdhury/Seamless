package com.seamless.player.ui.nav

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import kotlin.math.abs

/** Cinema Pan. All optics use the same spring and stop drawing once the landing fades. */
internal class ProjectorBeamDrawable(private val dp: Float) : Drawable() {
    private val mask = Path()
    private val cone = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaft = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private var night = false
    private var x = 0f
    private var speed = 0f
    private var slot = 1f
    private var flash = 0f
    private var phase = 0f

    fun configure(accent: Int, dark: Boolean) {
        night = dark
        val light = if (dark) ColorUtils.blendARGB(accent, Color.WHITE, .28f) else accent
        val clear = ColorUtils.setAlphaComponent(light, 0)
        paint.color = if (dark) Color.WHITE else accent
        shaft.shader = LinearGradient(0f, 0f, 0f, 1f, light, clear, Shader.TileMode.CLAMP)
        glow.shader = RadialGradient(0f, 0f, 1f, light, clear, Shader.TileMode.CLAMP)
    }

    override fun onBoundsChange(bounds: Rect) {
        mask.rewind()
        val h = bounds.height().toFloat()
        mask.addRoundRect(0f, 0f, bounds.width().toFloat(), h, h/2, h/2, Path.Direction.CW)
    }

    fun update(center: Float, width: Float, velocity: Float, bloom: Float, time: Float) {
        x = center
        slot = width.coerceAtLeast(1f)
        speed = (velocity / slot).coerceIn(-9f, 9f)
        flash = bloom
        phase = time
        invalidateSelf()
    }

    private fun Canvas.halo(y: Float, rx: Float, ry: Float, opacity: Int) {
        save()
        translate(0f, y)
        scale(rx, ry)
        glow.alpha = opacity
        drawCircle(0f, 0f, 1f, glow)
        restore()
    }

    override fun draw(canvas: Canvas) = with(canvas) {
        val h = bounds.height().toFloat()
        val travel = abs(speed) / 9f
        save()
        clipPath(mask)
        translate(x, 0f)
        halo(0f, slot * .68f, 4 * dp, 185)
        halo(h * .54f, slot * .56f, h * .78f, if (night) 58 else 37)
        halo(h - 2 * dp, slot * .39f, 7 * dp, 74)
        save()
        translate(0f, 4 * dp)
        skew(-speed * .052f, 0f)
        scale(slot * (.47f - travel * .14f), h)
        cone.rewind()
        cone.moveTo(-.19f, 0f)
        cone.lineTo(.19f, 0f)
        cone.lineTo(1f, 1f)
        cone.lineTo(-1f, 1f)
        cone.close()
        shaft.alpha = ((if (night) 103 else 68) * (1 - .35f * travel)).toInt()
        drawPath(cone, shaft)
        if (night) {
            paint.alpha = 100
            for (i in 0..6) {
                val y = 1f - ((i * .37f + phase * .26f) % 1f)
                val dx = ((i * 43 % 71) / 71f - .5f) * (y + .25f)
                drawCircle(dx, y, .009f, paint)
            }
        }
        scale(.48f, 1f)
        drawPath(cone, shaft)
        restore()
        halo(4 * dp, slot * .29f, 13 * dp, 173)
        if (flash > 0f) halo(4 * dp, slot * (.72f - flash * .4f), h * .65f, (flash * 140).toInt())
        val w = dp * (10f + 7f * travel)
        paint.alpha = 255
        drawRoundRect(-w, 2 * dp, w, 5 * dp, 2 * dp, 2 * dp, paint)
        restore()
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
