package com.seamless.player.ui.settings

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.seamless.player.R
import com.seamless.player.data.NavStyle
import com.seamless.player.data.Prefs
import com.seamless.player.data.SeekBarStyle
import com.seamless.player.databinding.DialogStylePickerBinding
import com.seamless.player.databinding.ItemNavChoiceBinding
import com.seamless.player.databinding.ItemSeekBarChoiceBinding
import com.seamless.player.ui.player.TimelineBar

/**
 * The two pickers where a look is chosen by looking at it.
 *
 * Both used to be a list of names in a dropdown, which worked while the styles were free and
 * everybody could simply try them. It stops working the moment four of them are behind a price:
 * nobody can picture *Neumorphic Blue* or *Film strip* from the words, and asking someone to pay
 * for a name is asking them to guess. So each row draws the thing itself, with the real
 * components the player and the library use rather than a drawing of them, and the paid ones look
 * exactly like the free ones apart from a small badge. What is being sold is a look; the only
 * honest way to sell a look is to show it, working.
 *
 * The card is quiet on purpose: one surface, one stage, no glow, and the specimen given most of
 * the room. A locked row does not refuse the tap either — it closes the picker and opens the
 * offer, which is the one place the price belongs.
 */
class StylePicker(
    private val context: Context,
    private val inflater: LayoutInflater,
    private val prefs: Prefs,
    /** A paid style was tapped: show what the unlock is. */
    private val onLocked: () -> Unit,
    /** A style was chosen, so whatever is behind this can follow it. */
    private val onChosen: () -> Unit,
) {

    fun showTimelines() {
        val binding = DialogStylePickerBinding.inflate(inflater)
        val applied = prefs.appliedSeekBarStyle
        lateinit var dialog: AlertDialog

        SeekBarStyle.entries.forEach { style ->
            val row = ItemSeekBarChoiceBinding.inflate(inflater, binding.list, true)
            val locked = style.pro && !prefs.proUnlocked
            row.name.setText(timelineLabel(style))
            // The same component the player draws, told it is standing on a card rather than over
            // a film, which is what decides whether its neutrals are white or graphite.
            row.preview.ground = TimelineBar.Ground.SURFACE
            row.preview.style = style
            // Looked at, not scrubbed: the bar ignores touch so the card's own tap always wins.
            row.preview.isEnabled = false
            row.preview.setDuration(PREVIEW_DURATION_MS)
            row.preview.setBufferedPosition(PREVIEW_BUFFERED_MS)
            row.preview.setPosition(PREVIEW_POSITION_MS)
            dress(row.root, row.badge, row.check, style.pro, chosen = style == applied)
            row.root.setOnClickListener {
                dialog.dismiss()
                if (locked) onLocked() else choose { prefs.seekBarStyle = style }
            }
        }

        dialog = build(binding, R.string.settings_seek_bar_title, null)
    }

    fun showNavBars() {
        val binding = DialogStylePickerBinding.inflate(inflater)
        val applied = prefs.appliedNavStyle
        lateinit var dialog: AlertDialog

        NavStyle.entries.forEach { style ->
            val row = ItemNavChoiceBinding.inflate(inflater, binding.list, true)
            val locked = style.pro && !prefs.proUnlocked
            row.name.setText(navLabel(style))
            // A capsule that blurs what is behind it needs something to be a view of.
            row.stage.clipToOutline = true
            row.bar.backdrop = row.backdrop
            row.bar.setStyle(style)
            row.bar.select(row.previewShorts.id, false)
            // The demonstration is the motion, so the tabs keep working: each style moves its
            // selection its own way, and one tap shows it better than any description.
            listOf(row.previewLibrary, row.previewShorts, row.previewSettings).forEach { tab ->
                tab.setOnClickListener { row.bar.select(tab.id, true) }
            }
            // Everything around the capsule chooses the style.
            row.stage.setOnClickListener { row.root.performClick() }
            dress(row.root, row.badge, row.check, style.pro, chosen = style == applied)
            row.root.setOnClickListener {
                dialog.dismiss()
                if (locked) onLocked() else choose { prefs.navStyle = style }
            }
        }

        dialog = build(binding, R.string.settings_nav_style_title, R.string.picker_nav_hint)
    }

    private fun choose(write: () -> Unit) {
        write()
        onChosen()
    }

    /**
     * The dialog itself.
     *
     * The scrim is taken a little past Android's default because the screen underneath this one
     * carries the real navigation capsule, and at the usual dim it sits there as a second, equally
     * sharp navigation bar competing with the previews. Dimming what is already there beats
     * painting something over it.
     */
    private fun build(binding: DialogStylePickerBinding, title: Int, hint: Int?): AlertDialog {
        val builder = AlertDialog.Builder(context)
            .setTitle(title)
            .setView(binding.root)
            .setNegativeButton(R.string.action_close, null)
        if (hint != null) builder.setMessage(hint)
        val dialog = builder.create()
        dialog.window?.setDimAmount(DIM)
        dialog.show()
        return dialog
    }

    /**
     * Marks a row as paid for, as free, as chosen, or as several of those.
     *
     * Once the unlock is bought both badges go: with nothing left to buy they would be noise on
     * every row for ever. The padding is put back by hand because a background set from code
     * carries its own, and a ripple's own is nothing.
     */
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
        check.visibility = if (chosen) View.VISIBLE else View.GONE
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

        /** Past Android's 0.6: the real capsule underneath must not read as a second preview. */
        private const val DIM = 0.72f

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
