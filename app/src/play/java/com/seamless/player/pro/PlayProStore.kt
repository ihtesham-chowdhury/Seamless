package com.seamless.player.pro

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.seamless.player.util.Log

/**
 * The Play build's shop: one non-consumable product, bought once.
 *
 * Deliberately small. There is no server, no receipt validation and no account of our own — the
 * only question this asks Play is "does this account own the unlock", and the only thing it does
 * with the answer is let four timelines and two navigation bars be chosen. A pirated unlock costs
 * nothing anyone paid for, and the source is public anyway; what would cost something is a user
 * who paid and cannot use it, so every uncertain answer here leans towards leaving the user alone
 * rather than locking them out.
 *
 * Callbacks come back on the main thread, because every caller is a view.
 */
class PlayProStore(private val context: Context) : ProStore {

    private val main = Handler(Looper.getMainLooper())

    /** Set for the length of one purchase flow; Play answers through the listener below. */
    private var pending: ((Boolean) -> Unit)? = null

    private val updates = PurchasesUpdatedListener { result, purchases ->
        val owned = result.responseCode == BillingResponseCode.OK &&
            purchases.orEmpty().any { accept(it) }
        if (result.responseCode != BillingResponseCode.OK &&
            result.responseCode != BillingResponseCode.USER_CANCELED
        ) {
            Log.e(TAG, "purchase failed: ${result.responseCode} ${result.debugMessage}")
        }
        finish(owned)
    }

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(updates)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        // Play's service can be restarted under us; without this every call after that fails
        // until something reconnects by hand.
        .enableAutoServiceReconnection()
        .build()

    private fun connected(then: (Boolean) -> Unit) {
        if (client.isReady) {
            then(true)
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                then(result.responseCode == BillingResponseCode.OK)
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun details(then: (ProductDetails?) -> Unit) {
        val query = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ProStore.PRODUCT_ID)
                        .setProductType(ProductType.INAPP)
                        .build()
                )
            )
            .build()
        client.queryProductDetailsAsync(query) { result, products ->
            if (result.responseCode != BillingResponseCode.OK) {
                Log.e(TAG, "product lookup failed: ${result.responseCode} ${result.debugMessage}")
            }
            then(products.productDetailsList.firstOrNull())
        }
    }

    override fun price(onResult: (String?) -> Unit) {
        connected { ready ->
            if (!ready) {
                main.post { onResult(null) }
                return@connected
            }
            details { product ->
                val offer = product?.oneTimePurchaseOfferDetailsList?.firstOrNull()
                main.post { onResult(offer?.formattedPrice) }
            }
        }
    }

    override fun purchase(activity: Activity, onDone: (Boolean) -> Unit) {
        pending = onDone
        connected { ready ->
            if (!ready) {
                finish(false)
                return@connected
            }
            details { product ->
                // Since Billing 8 a one-time product carries offers like a subscription does, and
                // the flow will not start without the token of the one being bought.
                val token = product?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
                if (product == null || token == null) {
                    finish(false)
                    return@details
                }
                val flow = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(
                        listOf(
                            BillingFlowParams.ProductDetailsParams.newBuilder()
                                .setProductDetails(product)
                                .setOfferToken(token)
                                .build()
                        )
                    )
                    .build()
                main.post { client.launchBillingFlow(activity, flow) }
            }
        }
    }

    override fun refresh(onResult: (Boolean?) -> Unit) {
        connected { ready ->
            if (!ready) {
                // Not an answer: the device may be offline, or Play may be missing entirely.
                main.post { onResult(null) }
                return@connected
            }
            val query = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
            client.queryPurchasesAsync(query) { result, purchases ->
                val answer = if (result.responseCode == BillingResponseCode.OK) {
                    purchases.any { accept(it) }
                } else {
                    null
                }
                main.post { onResult(answer) }
            }
        }
    }

    /**
     * True when this purchase is the unlock and is really paid for.
     *
     * A purchase that has not been acknowledged within three days is refunded automatically by
     * Play, so the acknowledgement is not optional bookkeeping: skipping it takes the money back
     * from someone who is still using what they bought.
     */
    private fun accept(purchase: Purchase): Boolean {
        if (ProStore.PRODUCT_ID !in purchase.products) return false
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return false
        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.acknowledgePurchase(params) { result ->
                if (result.responseCode != BillingResponseCode.OK) {
                    Log.e(TAG, "acknowledge failed: ${result.responseCode}")
                }
            }
        }
        return true
    }

    private fun finish(owned: Boolean) {
        val callback = pending ?: return
        pending = null
        main.post { callback(owned) }
    }

    override fun release() {
        pending = null
        client.endConnection()
    }

    private companion object {
        const val TAG = "PlayProStore"
    }
}
