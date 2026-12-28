package com.seamless.player.ui.settings

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.seamless.player.R
import com.seamless.player.data.NavStyle
import com.seamless.player.data.Prefs
import com.seamless.player.data.SeekBarStyle
import com.seamless.player.databinding.DialogStylePickerBinding
import com.seamless.player.databinding.ItemSeekBarChoiceBinding
import com.seamless.player.ui.player.TimelineBar
import android.app.Dialog
import android.widget.ImageView
import android.widget.LinearLayout
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.ui.TimeBar
import com.seamless.player.ui.player.ControlSkin
import com.seamless.player.util.formatDuration

class StylePicker(
    private val context: Context,
    private val inflater: LayoutInflater,
    private val prefs: Prefs,
    /** A paid style was tapped: show what the unlock is. */
    private val onLocked: () -> Unit,
    /** A style was chosen, so whatever is behind this can follow it. */
    private val onChosen: () -> Unit,
) {

    fun showTimelines() = show(false)

    fun showNavBars() = show(true)

    private fun show(nav: Boolean) {
        val b = DialogStylePickerBinding.inflate(inflater)
        val dialog = Dialog(context, android.R.style.Theme_Material_NoActionBar)
        dialog.setContentView(b.root)
        val window = requireNotNull(dialog.window)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        val config = context.resources.configuration
        val light = config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_NO
        androidx.core.view.WindowCompat.getInsetsController(window, b.root).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
        fun dp(size: Int) = (size * context.resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val pad = maxOf(dp(18), (view.width - dp(780)) / 2)
            view.setPadding(bars.left + pad, bars.top, bars.right + pad, bars.bottom)
            insets
        }
        val wide = config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp
        if (wide) {
            b.body.orientation = LinearLayout.HORIZONTAL
            listOf(b.sample, b.scroll).forEach {
                it.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }
            b.sample.setPadding(0, 0, dp(14), 0)
        }
        b.stage.layoutParams.height = dp(if (wide) (config.screenHeightDp - 250).coerceIn(104, 190)
            else (config.screenHeightDp / 5).coerceIn(100, 205))
        b.stage.clipToOutline = true
        b.title.setText(if (nav) R.string.settings_nav_style_title else R.string.settings_seek_bar_title)
        b.hint.setText(if (nav) R.string.preview_tabs else R.string.preview_seek)
        b.close.setOnClickListener { dialog.dismiss() }
        val decorators = mutableListOf<(Int) -> Unit>()
        var pending = if (nav) prefs.appliedNavStyle.ordinal else prefs.appliedSeekBarStyle.ordinal
        val onPreview: (Int) -> Unit
        var cleanup: () -> Unit = {}

        fun locked(i: Int) = !prefs.proUnlocked &&
            (if (nav) NavStyle.entries[i].pro else SeekBarStyle.entries[i].pro)

        fun choose(i: Int) {
            pending = i
            decorators.forEach { it(i) }
            val label = if (nav) navLabel(NavStyle.entries[i]) else timelineLabel(SeekBarStyle.entries[i])
            b.commit.text = if (locked(i)) context.getString(R.string.view_pro_options)
                else context.getString(R.string.apply_style, context.getString(label))
        }

        if (nav) {
            b.title.textSize = 20f
            b.body.gravity = android.view.Gravity.CENTER
            b.sample.visibility = View.GONE
            b.scroll.visibility = View.GONE
            val pager = androidx.viewpager2.widget.ViewPager2(context)
            val rv = pager.getChildAt(0) as androidx.recyclerview.widget.RecyclerView
            val accent = com.google.android.material.color.MaterialColors.getColor(b.root,
                androidx.appcompat.R.attr.colorPrimary)
            val border = androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 184)
            val radius = dp(26).toFloat()
            val styles = NavStyle.entries
            val title = TextView(context).apply {
                textSize = 19f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = android.view.Gravity.CENTER
                setPadding(0, dp(14), 0, dp(5))
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            val details = TextView(context).apply {
                gravity = android.view.Gravity.CENTER
                textSize = 13f
                alpha = .78f
            }
            val dots = LinearLayout(context).apply { gravity = android.view.Gravity.CENTER }
            val info = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                addView(title, -1, -2)
                addView(details, -1, -2)
                addView(dots, -1, dp(48))
            }
            val landscape = wide || config.screenHeightDp < 460 && config.screenWidthDp > 500
            b.body.orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            val deckHeight = if (landscape) -1 else dp((config.screenHeightDp - 350).coerceIn(108, 275))
            b.body.addView(pager, LinearLayout.LayoutParams(if (landscape) 0 else -1,
                deckHeight, if (landscape) 1.4f else 0f))
            b.body.addView(android.widget.ScrollView(context).apply { addView(info) },
                LinearLayout.LayoutParams(if (landscape) 0 else -1, -2, if (landscape) 1f else 0f))
            rv.clipToPadding = false
            rv.overScrollMode = View.OVER_SCROLL_NEVER
            val peek = dp(if (landscape) 14 else 20)
            rv.setPadding(peek, 0, peek, 0)
            pager.offscreenPageLimit = 2
            class Card(val host: android.widget.FrameLayout) : androidx.recyclerview.widget.RecyclerView.ViewHolder(host)
            pager.adapter = object : androidx.recyclerview.widget.RecyclerView.Adapter<Card>() {
                override fun getItemCount() = styles.size
                override fun onCreateViewHolder(parent: ViewGroup, type: Int) =
                    Card(android.widget.FrameLayout(context).apply {
                        layoutParams = androidx.recyclerview.widget.RecyclerView.LayoutParams(-1, -1)
                    })
                override fun onBindViewHolder(holder: Card, position: Int) {
                    val sample = com.seamless.player.databinding.NavStageBinding.inflate(inflater)
                    val card = sample.root
                    holder.host.removeAllViews()
                    holder.host.addView(card, android.widget.FrameLayout.LayoutParams(-1, -1).apply {
                        marginStart = dp(4)
                        marginEnd = dp(4)
                    })
                    card.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(android.graphics.Color.BLACK)
                        cornerRadius = radius
                    }
                    card.clipToOutline = true
                    card.foreground = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = radius
                        setStroke(dp(2), border)
                    }
                    sample.wall.background = null
                    sample.backdrop.addView(scene(), -1, -1)
                    sample.bar.backdrop = sample.backdrop
                    (sample.bar.layoutParams as ViewGroup.MarginLayoutParams).apply {
                        bottomMargin = dp(14)
                        marginStart = dp(9)
                        marginEnd = dp(9)
                    }
                    sample.bar.setStyle(styles[position])
                    sample.bar.select(sample.previewShorts.id, false)
                    listOf(sample.previewLibrary, sample.previewShorts, sample.previewSettings).forEach { tab ->
                        tab.setOnClickListener { sample.bar.select(tab.id, true) }
                    }
                    card.setOnClickListener { pager.setCurrentItem(position, true) }
                }
            }
            pager.setPageTransformer { page, offset ->
                val distance = kotlin.math.abs(offset).coerceAtMost(1f)
                page.scaleY = 1f - .08f * distance
                page.alpha = 1f - .58f * distance
                (page as ViewGroup).getChildAt(0).foreground?.alpha = (255 * (1 - distance)).toInt()
            }
            styles.forEachIndexed { i, style ->
                dots.addView(android.widget.FrameLayout(context).apply {
                    contentDescription = context.getString(navLabel(style))
                    setOnClickListener { pager.setCurrentItem(i, true) }
                    addView(View(context), android.widget.FrameLayout.LayoutParams(dp(6), dp(6), android.view.Gravity.CENTER))
                }, dp(36), dp(48))
            }
            fun describe(i: Int) {
                val style = styles[i]
                title.setText(navLabel(style))
                details.setText(when (style) {
                    NavStyle.GLASS -> R.string.motion_frost
                    NavStyle.ISLAND -> R.string.motion_beam
                    NavStyle.LIQUID -> R.string.motion_liquid
                })
                styles.indices.forEach { n ->
                    val button = dots.getChildAt(n) as ViewGroup
                    button.isSelected = n == i
                    val dot = button.getChildAt(0)
                    dot.background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dp(4).toFloat()
                        setColor(accent)
                    }
                    dot.alpha = if (i == n) 1f else .3f
                    dot.layoutParams = dot.layoutParams.apply { width = dp(if (i == n) 20 else 6) }
                }
            }
            pager.setCurrentItem(pending, false)
            pager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    choose(position)
                    describe(position)
                }
            })
            onPreview = { describe(it) }
        } else {
            b.stage.addView(scene(), -1, -1)
            val controls = inflater.inflate(R.layout.player_controls, b.stage, false)
            b.stage.addView(controls)
            val sample = Demo(controls)
            cleanup = { sample.stop() }
            onPreview = { ControlSkin.apply(controls, SeekBarStyle.entries[it]) }
            SeekBarStyle.entries.forEachIndexed { i, style ->
                val row = ItemSeekBarChoiceBinding.inflate(inflater, b.list, true)
                row.name.setText(timelineLabel(style))
                row.preview.apply {
                    staticPreview = true
                    ground = TimelineBar.Ground.SURFACE
                    this.style = style
                    isEnabled = false
                    setDuration(PREVIEW_DURATION_MS)
                    setBufferedPosition(PREVIEW_BUFFERED_MS)
                    setPosition(PREVIEW_POSITION_MS)
                }
                decorators += { dress(row.root, row.badge, row.check, style.pro, i == it) }
                row.root.setOnClickListener { choose(i); onPreview(i) }
            }
        }
        choose(pending)
        onPreview(pending)
        b.commit.setOnClickListener {
            dialog.dismiss()
            if (locked(pending)) onLocked() else {
                if (nav) prefs.navStyle = NavStyle.entries[pending]
                else prefs.seekBarStyle = SeekBarStyle.entries[pending]
                onChosen()
            }
        }
        dialog.setOnDismissListener { cleanup() }
        dialog.show()
        window.setLayout(-1, -1)
    }

    private fun scene() = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageResource(R.drawable.preview_alpine)
    }

    private class Demo(private val controls: View) : TimeBar.OnScrubListener {
        private val bar = controls.findViewById<TimelineBar>(R.id.exo_progress)
        private val play = controls.findViewById<ImageView>(R.id.exo_play_pause)
        private var position = PREVIEW_POSITION_MS
        private var playing = false
        private var last = 0L
        private val tick = object : Runnable {
            override fun run() {
                val now = android.os.SystemClock.uptimeMillis()
                update(position + now - last)
                last = now
                if (position == PREVIEW_DURATION_MS) playing = false
                if (playing) bar.postDelayed(this, 50)
            }
        }

        init {
            val density = controls.resources.displayMetrics.density
            listOf(R.id.btn_prev, R.id.exo_play_pause, R.id.btn_next).forEach { id ->
                val button = controls.findViewById<View>(id)
                val size = ((if (id == R.id.exo_play_pause) 44 else 36) * density).toInt()
                (button.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    width = size
                    height = size
                    marginStart = 0
                    marginEnd = 0
                }
                val p = size / 5
                button.setPadding(p, p, p, p)
            }
            bar.setDuration(PREVIEW_DURATION_MS)
            bar.setBufferedPosition(PREVIEW_BUFFERED_MS)
            bar.addListener(this)
            play.contentDescription = controls.context.getString(R.string.preview_play)
            play.setOnClickListener {
                playing = !playing
                if (position == PREVIEW_DURATION_MS) position = 0
                update(position)
                resumeClock()
            }
            controls.findViewById<View>(R.id.btn_prev).setOnClickListener { update(position - 10000) }
            controls.findViewById<View>(R.id.btn_next).setOnClickListener { update(position + 10000) }
            update(position)
        }

        private fun update(ms: Long) {
            position = ms.coerceIn(0L, PREVIEW_DURATION_MS)
            bar.setPosition(position)
            controls.findViewById<TextView>(R.id.exo_position).text = formatDuration(position)
            controls.findViewById<TextView>(R.id.time_remaining).text = "−" + formatDuration(PREVIEW_DURATION_MS - position)
            play.setImageResource(if (playing && position < PREVIEW_DURATION_MS)
                android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        }

        fun stop() { bar.removeCallbacks(tick) }
        private fun resumeClock() {
            stop()
            last = android.os.SystemClock.uptimeMillis()
            if (playing) bar.post(tick)
        }
        override fun onScrubStart(timeBar: TimeBar, position: Long) { stop() }
        override fun onScrubMove(timeBar: TimeBar, position: Long) { update(position) }
        override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
            update(position)
            resumeClock()
        }
    }

    private fun dress(row: View, badge: TextView, check: View, paid: Boolean, chosen: Boolean) {
        val showBadge = !prefs.proUnlocked
        badge.visibility = if (showBadge) View.VISIBLE else View.GONE
        if (showBadge) {
            badge.setText(if (paid) R.string.pro_chip else R.string.free_chip)
            badge.setBackgroundResource(
                if (paid) R.drawable.pro_chip_bg else R.drawable.free_chip_bg
            )
            badge.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (paid) R.color.badge_pro_ink else R.color.badge_free_ink,
                )
            )
        }
        row.isSelected = chosen
        check.visibility = View.VISIBLE
        (check as ImageView).setImageResource(if (chosen) R.drawable.ic_check_circle else R.drawable.ic_radio_off)
        check.alpha = if (chosen) 1f else 0.55f
        val start = row.paddingStart
        val top = row.paddingTop
        val end = row.paddingEnd
        val bottom = row.paddingBottom
        row.setBackgroundResource(
            if (chosen) R.drawable.picker_row_selected_bg else R.drawable.picker_row_bg
        )
        row.setPaddingRelative(start, top, end, bottom)
    }

    companion object {
        /** A made-up film, part way through, with a little more buffered than played. */
        private const val PREVIEW_DURATION_MS = 100_000L
        private const val PREVIEW_POSITION_MS = 45_000L
        private const val PREVIEW_BUFFERED_MS = 62_000L


        /** Also used by the Settings rows, which say what is in effect underneath them. */
        fun timelineLabel(style: SeekBarStyle) = when (style) {
            SeekBarStyle.WAVE -> R.string.seek_bar_wave
            SeekBarStyle.THREAD -> R.string.seek_bar_thread
            SeekBarStyle.SOFT -> R.string.seek_bar_soft
            SeekBarStyle.MINIMAL -> R.string.seek_bar_minimal
            SeekBarStyle.HIGHLIGHT -> R.string.seek_bar_highlight
            SeekBarStyle.FILM -> R.string.seek_bar_film
        }

        fun navLabel(style: NavStyle) = when (style) {
            NavStyle.GLASS -> R.string.nav_style_glass
            NavStyle.ISLAND -> R.string.nav_style_island
            NavStyle.LIQUID -> R.string.nav_style_liquid
        }
    }
}
