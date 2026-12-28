package com.seamless.player.ui.library

import android.content.res.Configuration
import com.seamless.player.util.applyTopSystemInset
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.updatePadding
import com.seamless.player.data.NavStyle
import com.seamless.player.ui.nav.BackdropFrame
import com.seamless.player.ui.nav.GlassView
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView

/** A single themed overlay. No bitmap copies, blur passes or offscreen layers while scrolling. */
internal fun RecyclerView.addLibraryFade(column: LinearLayout) {
    if (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES) {
        // Both library layouts have a toolbar, a collapsible search field, then the list area.
        val toolbar = column.getChildAt(0)
        val search = column.getChildAt(1)
        val area = column.getChildAt(2)
        column.removeAllViews()
        val layers = FrameLayout(context)
        column.addView(layers, -1, -1)
        val backdrop = BackdropFrame(context).apply { capturing = true }
        layers.addView(backdrop, -1, -1)
        backdrop.addView(area, -1, -1)
        val glass = GlassView(context).apply {
            corners = GlassView.Corners.HEADER
            source = backdrop
            configure(NavStyle.GLASS, false)
            strength = 0f
        }
        backdrop.onBackdropChanged = { glass.invalidate() }
        layers.addView(glass, -1, 0)
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(toolbar)
            addView(search)
        }
        layers.addView(controls, -1, -2)
        controls.applyTopSystemInset()
        controls.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val headerHeight = bottom - top
            if (glass.layoutParams.height != headerHeight) {
                glass.layoutParams = glass.layoutParams.apply { this.height = headerHeight }
                updatePadding(top = headerHeight)
            }
        }
        val distance = 8 * resources.displayMetrics.density
        addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                glass.strength = if (!rv.canScrollVertically(-1)) 0f else
                    rv.layoutManager?.findViewByPosition(0)?.let { (rv.paddingTop - it.top) / distance } ?: 1f
            }
        })
        return
    }
    val colors = context.obtainStyledAttributes(intArrayOf(android.R.attr.colorBackground))
    val surface = colors.getColor(0, 0)
    colors.recycle()
    val depth = 30f * resources.displayMetrics.density
    val fade = Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, depth,
            intArrayOf(surface, ColorUtils.setAlphaComponent(surface, 160),
                ColorUtils.setAlphaComponent(surface, 38), ColorUtils.setAlphaComponent(surface, 0)),
            floatArrayOf(0f, .32f, .76f, 1f), Shader.TileMode.CLAMP)
    }
    addItemDecoration(object : RecyclerView.ItemDecoration() {
        override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val first = parent.layoutManager?.findViewByPosition(0)
            val distance = if (first == null) depth else (parent.paddingTop - first.top).toFloat()
            if (distance <= 0 || !parent.canScrollVertically(-1)) return
            canvas.save()
            canvas.scale(1f, (distance / depth).coerceAtMost(1f))
            canvas.drawRect(0f, 0f, parent.width.toFloat(), depth, fade)
            canvas.restore()
        }
    })
}
