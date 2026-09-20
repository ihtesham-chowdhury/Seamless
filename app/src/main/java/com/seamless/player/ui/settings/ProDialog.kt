package com.seamless.player.ui.settings

import android.app.Activity
import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.seamless.player.R
import com.seamless.player.data.Prefs
import com.seamless.player.databinding.DialogProBinding
import com.seamless.player.pro.ProStore

/**
 * The offer, shown when a paid style is tapped or the Pro row is opened.
 *
 * It says what the unlock is and what it costs, once, and then gets out of the way. No countdown,
 * no crossed-out price, no second dialog asking again on the way out: everything behind it is
 * decoration, and an app that nags about decoration is worse than one that never sold it.
 *
 * The price comes from Play rather than from a string, because Play states it in the buyer's own
 * currency and a number typed into a layout is wrong everywhere but one country. Restore is here
 * for the same reason the entitlement is re-read at launch: a purchase belongs to a Google
 * account, and phones change.
 */
object ProDialog {

    fun show(
        activity: Activity,
        inflater: LayoutInflater,
        prefs: Prefs,
        store: ProStore?,
        onUnlocked: () -> Unit,
    ) {
        val binding = DialogProBinding.inflate(inflater)
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.pro_title)
            .setView(binding.root)
            .setPositiveButton(R.string.pro_unlock, null)
            .setNeutralButton(R.string.pro_restore, null)
            .setNegativeButton(R.string.pro_not_now, null)
            .create()

        // The buttons are wired after the dialog is shown, because a button wired through the
        // builder dismisses the dialog the moment it is pressed, and both of these have to stay
        // up while Play answers.
        dialog.setOnShowListener {
            val buy = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            val restore = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
            if (store == null) {
                // No Play on this device, or a build with no shop in it at all.
                buy.isEnabled = false
                restore.isEnabled = false
                binding.note.setText(R.string.pro_unavailable)
                return@setOnShowListener
            }

            store.price { price ->
                if (price != null) buy.text = activity.getString(R.string.pro_unlock_price, price)
            }

            buy.setOnClickListener {
                buy.isEnabled = false
                store.purchase(activity) { bought ->
                    buy.isEnabled = true
                    if (bought) {
                        prefs.proUnlocked = true
                        dialog.dismiss()
                        onUnlocked()
                    }
                }
            }

            restore.setOnClickListener {
                restore.isEnabled = false
                store.refresh { owned ->
                    restore.isEnabled = true
                    when (owned) {
                        true -> {
                            prefs.proUnlocked = true
                            dialog.dismiss()
                            onUnlocked()
                        }
                        false -> toast(activity, R.string.pro_restore_none)
                        null -> toast(activity, R.string.pro_unavailable)
                    }
                }
            }
        }
        dialog.show()
    }

    private fun toast(activity: Activity, message: Int) =
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
}
