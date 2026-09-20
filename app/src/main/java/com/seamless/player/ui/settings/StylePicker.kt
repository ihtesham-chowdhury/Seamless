package com.seamless.player.ui.settings

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import com.seamless.player.R
import com.seamless.player.data.NavStyle
import com.seamless.player.data.Prefs
import com.seamless.player.data.SeekBarStyle
import com.seamless.player.databinding.DialogStylePickerBinding
import com.seamless.player.databinding.ItemNavChoiceBinding
import com.seamless.player.databinding.ItemSeekBarChoiceBinding

/**
 * The two pickers where a look is chosen by looking at it.
 *
 * Both used to be a list of names in a dropdown, which worked while the styles were free and
 * everybody could simply try them. It stops working the moment four of them are behind a price:
 * nobody can picture *Neumorphic Blue* or *Film strip* from the words, and asking someone to pay
 * for a name is asking them to guess. So each row draws the thing itself — a real timeline bar
 * with a position on it, a real navigation capsule over a stand-in wall — and the locked ones are
 * shown exactly like the rest, with a small mark, rather than hidden or greyed into mush. What is
 * being sold is a look; the only honest way to sell it is to show it.
 *
 * A locked row does not refuse the tap. It closes the picker and opens the offer, which is the
 * one moment the price is worth mentioning.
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
            // Looked at, not scrubbed: the bar ignores touch so the row's own tap always wins.
            row.preview.isEnabled = false
            row.preview.style = style
            row.preview.setDuration(PREVIEW_DURATION_MS)
            row.preview.setBufferedPosition(PREVIEW_BUFFERED_MS)
            row.preview.setPosition(PREVIEW_POSITION_MS)
            dress(row.root, row.pro, row.check, locked, chosen = style == applied)
            row.root.setOnClickListener {
                dialog.dismiss()
                if (locked) {
                    onLocked()
                } else {
                    prefs.seekBarStyle = style
                    onChosen()
                }
            }
        }

        dialog = AlertDialog.Builder(context)
            .setTitle(R.string.settings_seek_bar_title)
            .setView(binding.root)
            .setNegativeButton(R.string.action_close, null)
            .show()
    }

    fun showNavBars() {
        val binding = DialogStylePickerBinding.inflate(inflater)
        val applied = prefs.appliedNavStyle
        lateinit var dialog: AlertDialog

        NavStyle.entries.forEach { style ->
            val row = ItemNavChoiceBinding.inflate(inflater, binding.list, true)
            val locked = style.pro && !prefs.proUnlocked
            row.name.setText(navLabel(style))
            // The capsule is a view of what is behind it, so it is given something to be a view of.
            row.stage.clipToOutline = true
            row.bar.backdrop = row.backdrop
            row.bar.setStyle(style)
            row.bar.select(row.previewShorts.id, false)
            // The bar would happily take the tap and do nothing with it.
            row.shield.setOnClickListener { row.root.performClick() }
            dress(row.root, row.pro, row.check, locked, chosen = style == applied)
            row.root.setOnClickListener {
                dialog.dismiss()
                if (locked) {
                    onLocked()
                } else {
                    prefs.navStyle = style
                    onChosen()
                }
            }
        }

        dialog = AlertDialog.Builder(context)
            .setTitle(R.string.settings_nav_style_title)
            .setView(binding.root)
            .setNegativeButton(R.string.action_close, null)
            .show()
    }

    /**
     * Marks a row as paid for, as chosen, or as neither.
     *
     * The padding is put back by hand because a background set from code carries its own, and
     * a ripple's own is nothing — which would leave every row's text against its edge.
     */
    private fun dress(row: View, pro: View, check: View, locked: Boolean, chosen: Boolean) {
        pro.visibility = if (locked) View.VISIBLE else View.GONE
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
