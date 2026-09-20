package com.seamless.player.pro

import android.app.Activity
import android.content.Context

/**
 * The shop, as the rest of the app sees it.
 *
 * Only one build has a shop. Google's billing library is closed source, so it is in the `play`
 * flavour alone and the F-Droid build never contains a line of it — which is also why the
 * implementation is found by name here rather than linked against: code in `main` that named the
 * class directly would not compile in the flavour where the class does not exist.
 *
 * Everything the unlock affects is decoration. A build with no shop, and a device with no Play,
 * behave as though the unlock is already granted, because there is no honest way to sell it there
 * and no reason to withhold it. See [com.seamless.player.data.Prefs.proUnlocked].
 */
interface ProStore {

    /** The price of the unlock, formatted by Play in the buyer's own currency, or null if unknown. */
    fun price(onResult: (String?) -> Unit)

    /** Opens Play's purchase sheet. [onDone] is true once the purchase is owned and acknowledged. */
    fun purchase(activity: Activity, onDone: (Boolean) -> Unit)

    /**
     * Asks Play what this Google account already owns: how a reinstall, a second phone or a
     * refund is noticed. True or false is an answer; null means Play could not be asked at all,
     * which must never be read as "not bought".
     */
    fun refresh(onResult: (Boolean?) -> Unit)

    fun release()

    companion object {
        /** The in-app product, as created in Play Console: one-time, non-consumable. */
        const val PRODUCT_ID = "seamless_pro"

        /**
         * The store for this build, or null where there is none to talk to.
         *
         * Found by name, for the reason in the interface comment. A missing class is the normal
         * case in the F-Droid build rather than an error, so the failure is quiet.
         */
        fun of(context: Context): ProStore? = runCatching {
            Class.forName("com.seamless.player.pro.PlayProStore")
                .getConstructor(Context::class.java)
                .newInstance(context.applicationContext) as ProStore
        }.getOrNull()
    }
}
