package com.seamless.player.ui.shorts

import android.app.Dialog
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.*
import com.google.android.material.button.MaterialButton
import com.seamless.player.data.Video
import com.seamless.player.util.Thumbnails
import com.seamless.player.util.formatDuration

internal fun ShortsActivity.showRemovalSheet(clip: Video, trash: Boolean, result: (Boolean) -> Unit) {
    val dialog = Dialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    fun color(light: String, night: String) = Color.parseColor(if (dark) night else light)
    val ink = color("#16161A", "#F4F4F7")
    val muted = color("#64646D", "#B4B4BF")
    val tile = color("#EAEAEF", "#2B2B33")
    val border = color("#15000000", "#19FFFFFF")
    fun shape(fill: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
    }
    val panel = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(12), dp(18), dp(20))
    }
    panel.addView(View(this).apply { background = shape(muted, 2); alpha = .5f },
        LinearLayout.LayoutParams(dp(36), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(18) })
    fun label(value: String, size: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(if (bold) ink else muted)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    val card = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(10), dp(10), dp(10))
        background = shape(tile, 16)
    }
    card.addView(ImageView(this).apply {
        background = shape(border, 10)
        clipToOutline = true
        scaleType = ImageView.ScaleType.CENTER_CROP
        Thumbnails.load(this, clip, android.util.Size(144, 192))
    }, dp(48), dp(64))
    card.addView(LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), 0, 0, 0)
        addView(label(clip.name, 13, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        addView(label(listOf(formatDuration(clip.durationMs), Formatter.formatFileSize(context, clip.sizeBytes),
            clip.folderName).joinToString("  ·  "), 11, false).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
    }, -1, -2)
    panel.addView(card, -1, -2)
    panel.addView(label(if (trash) "Move video to Trash?" else "Delete video permanently?", 17, true)
        .apply { setPadding(0, dp(18), 0, dp(6)) })
    panel.addView(label(if (trash) "Restore it in Settings → Trash within 7 days. Android will ask to delete the original after Seamless saves a copy."
        else "This video will be removed from your device and cannot be restored from Seamless.", 13, false))
    var confirmed = false
    val buttons = LinearLayout(this).apply { setPadding(0, dp(16), 0, 0) }
    buttons.addView(MaterialButton(this).apply {
        text = "Cancel"
        setTextColor(ink)
        backgroundTintList = ColorStateList.valueOf(tile)
        strokeColor = ColorStateList.valueOf(border)
        strokeWidth = dp(1)
        setOnClickListener { dialog.dismiss() }
    }, LinearLayout.LayoutParams(0, -2, 1f))
    buttons.addView(MaterialButton(this).apply {
        text = if (trash) "Move to Trash" else "Delete"
        setPadding(dp(8), 0, dp(8), 0)
        backgroundTintList = ColorStateList.valueOf(0xffe5484d.toInt())
        setTextColor(Color.WHITE)
        setOnClickListener { confirmed = true; dialog.dismiss() }
    }, LinearLayout.LayoutParams(0, -2, 1.25f).apply { marginStart = dp(8) })
    panel.addView(buttons)
    dialog.setContentView(ScrollView(this).apply { addView(panel) })
    dialog.setOnDismissListener { if (!isDestroyed && !isFinishing) result(confirmed) }
    dialog.window?.apply {
        setGravity(Gravity.BOTTOM)
        setDimAmount(.32f)
        attributes = attributes.apply { y = dp(16) }
        setBackgroundDrawable(shape(color("#F0FFFFFF", "#F018181E"), 28).apply { setStroke(dp(1), border) })
        if (Build.VERSION.SDK_INT >= 31) setBackgroundBlurRadius(dp(28))
        setLayout(minOf(dp(480), resources.displayMetrics.widthPixels - dp(28)), -2)
    }
    dialog.show()
}
