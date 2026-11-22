package com.threepointogames.movierecap.util

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.threepointogames.movierecap.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object PurchaseManager {
    private const val TAG = "PurchaseManager"
    const val PRODUCT_ID = "remove_ads_lifetime"
    private const val PREFS_NAME = "purchase_prefs"
    private const val PREF_KEY_AD_FREE = "ad_free_purchased"
    const val PRODUCT_ID_DOWNLOADS = "unlimited_downloads_lifetime"
    private const val PREF_KEY_UNLIMITED_DOWNLOADS = "unlimited_downloads_purchased"

    // Developer tip jar — consumable, so the same tier can be tipped more than once
    const val TIP_COFFEE = "tip_coffee"
    const val TIP_DONUT = "tip_donut"
    const val TIP_PIZZA = "tip_pizza"
    const val TIP_BURGER = "tip_burger"
    const val TIP_FEAST = "tip_feast"
    val TIP_PRODUCT_IDS = listOf(TIP_COFFEE, TIP_DONUT, TIP_PIZZA, TIP_BURGER, TIP_FEAST)

    private var billingClient: BillingClient? = null
    // Product of the purchase sheet last launched, for the purchase_flow_result event.
    private var lastFlowProductId: String? = null
    private var appContext: Context? = null

    // Observed by Compose — recompose automatically when these change
    var isAdFree by mutableStateOf(false)
        private set

    // Localized price string fetched from Google Play (e.g. "₱300.00", "$2.99", "€2,99")
    var productPrice by mutableStateOf("")
        private set

    var isUnlimitedDownloads by mutableStateOf(false)
        private set

    var productPriceDownloads by mutableStateOf("")
        private set

    // Tip product ID → localized price from Play (e.g. "₱59.00"). Missing = price not fetched yet.
    val tipPrices = mutableStateMapOf<String, String>()

    // True once a tip has been consumed — the tip dialog swaps to its thank-you panel.
    var tipThanksPending by mutableStateOf(false)
        private set

    fun clearTipThanks() {
        tipThanksPending = false
    }

    fun initialize(context: Context) {
        appContext = context.applicationContext

        // Restore from local cache immediately so the UI is correct on launch
        isAdFree = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_KEY_AD_FREE, false)
        isUnlimitedDownloads = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_KEY_UNLIMITED_DOWNLOADS, false)

        billingClient = BillingClient.newBuilder(context.applicationContext)
            .setListener { billingResult, purchases ->
                logFlowResult(billingResult)
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    purchases?.forEach { handlePurchase(context.applicationContext, it, isLive = true) }
                }
            }
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
            )
            .build()

        connect()
    }

    private fun connect() {
        billingClient?.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d(TAG, "Billing connected — verifying purchases...")
                    queryExistingPurchases()
                    fetchProductPrice()
                } else {
                    Log.w(TAG, "Billing setup failed: ${result.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w(TAG, "Billing disconnected — reconnecting...")
                connect()
            }
        })
    }

    private fun queryExistingPurchases() {
        val ctx = appContext ?: return
        CoroutineScope(Dispatchers.IO).launch {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            val (billingResult, purchases) = billingClient!!.queryPurchases(params)
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                Log.d(TAG, "Found ${purchases.size} existing purchase(s).")
                purchases.forEach { handlePurchase(ctx, it) }
            }
        }
    }

    private fun fetchProductPrice() {
        CoroutineScope(Dispatchers.IO).launch {
            val productIds = listOf(PRODUCT_ID, PRODUCT_ID_DOWNLOADS) + TIP_PRODUCT_IDS
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(productIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                })
                .build()
            val (result, detailsList) = billingClient?.queryProductDetails(params) ?: return@launch
            Log.d(TAG, "Product query: code=${result.responseCode} returned=${detailsList?.size ?: 0}/${productIds.size} ${result.debugMessage}")
            val returnedIds = detailsList?.map { it.productId }.orEmpty()
            (productIds - returnedIds.toSet()).takeIf { it.isNotEmpty() }?.let {
                Log.w(TAG, "Play did NOT return: $it — not yet propagated, inactive, or missing a price")
            }
            if (result.responseCode == BillingClient.BillingResponseCode.OK && !detailsList.isNullOrEmpty()) {
                detailsList.forEach { details ->
                    val price = details.oneTimePurchaseOfferDetails?.formattedPrice ?: ""
                    when (val id = details.productId) {
                        PRODUCT_ID -> productPrice = price
                        PRODUCT_ID_DOWNLOADS -> productPriceDownloads = price
                        in TIP_PRODUCT_IDS -> if (price.isNotEmpty()) tipPrices[id] = price
                    }
                    Log.d(TAG, "Price fetched for ${details.productId}: $price")
                }
            }
        }
    }

    // Coroutine wrappers over the Java callback API. The billing-ktx artifact for Billing 8
    // ships Kotlin 2.1 metadata, which this project's Kotlin 1.8 compiler cannot read, so the
    // plain `billing` artifact is used and these replace its suspend extensions.
    private suspend fun BillingClient.queryPurchases(
        params: QueryPurchasesParams
    ): Pair<BillingResult, List<Purchase>> = suspendCancellableCoroutine { cont ->
        queryPurchasesAsync(params) { result, purchases ->
            if (cont.isActive) cont.resume(result to purchases)
        }
    }

    private suspend fun BillingClient.queryProductDetails(
        params: QueryProductDetailsParams
    ): Pair<BillingResult, List<ProductDetails>> = suspendCancellableCoroutine { cont ->
        // Billing 8 returns a QueryProductDetailsResult; unfetched products are reported
        // separately rather than silently omitted.
        queryProductDetailsAsync(params) { result, detailsResult ->
            if (cont.isActive) cont.resume(result to detailsResult.productDetailsList)
        }
    }

    /**
     * [isLive] is true only for purchases arriving from the billing listener — i.e. one the
     * user just completed. Restored purchases replayed at startup pass false, so a tip whose
     * consume previously failed is retried without re-showing the thank-you panel.
     */
    private fun handlePurchase(context: Context, purchase: Purchase, isLive: Boolean = false) {
        val isRemoveAds = purchase.products.contains(PRODUCT_ID)
        val isUnlimitedDL = purchase.products.contains(PRODUCT_ID_DOWNLOADS)
        val isTip = purchase.products.any { it in TIP_PRODUCT_IDS }
        if (!isRemoveAds && !isUnlimitedDL && !isTip) return
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return

        // Tips are consumable: consuming implicitly acknowledges, and without it Play
        // would refuse a repeat purchase of the same tier. No entitlement is stored —
        // a tip unlocks nothing.
        if (isTip) {
            val params = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient?.consumeAsync(params) { result, _ ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    Log.w(TAG, "Tip consume failed: ${result.debugMessage}")
                }
            }
            // Thank the user regardless of the consume result — they were charged either way.
            if (isLive) tipThanksPending = true
            Log.d(TAG, "Tip received: ${purchase.products}")
            return
        }

        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient?.acknowledgePurchase(params) { result ->
                Log.d(TAG, "Acknowledge result: ${result.responseCode}")
            }
        }
        if (isRemoveAds) setAdFree(context, true)
        if (isUnlimitedDL) setUnlimitedDownloads(context, true)
    }

    private fun setAdFree(context: Context, value: Boolean) {
        isAdFree = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_KEY_AD_FREE, value)
            .apply()
        Log.d(TAG, "Ad-free set to: $value")
    }

    private fun setUnlimitedDownloads(context: Context, value: Boolean) {
        isUnlimitedDownloads = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_KEY_UNLIMITED_DOWNLOADS, value)
            .apply()
        Log.d(TAG, "Unlimited downloads set to: $value")
    }

    /**
     * Query [productId] and launch its Google Play purchase sheet.
     * [onError] is called on the main thread if the flow cannot start.
     */
    private fun launchFlow(activity: Activity, productId: String, onError: (String) -> Unit) {
        // Not billing logic: tells the app-open ad not to fire when the user returns from Play.
        AppOpenAdManager.notePurchaseFlowStarted()
        lastFlowProductId = productId
        AnalyticsManager.logPurchaseFlowStarted(productId)
        if (billingClient?.isReady != true) {
            connect()
            AnalyticsManager.logPurchaseFlowResult(productId, "error", BillingClient.BillingResponseCode.SERVICE_DISCONNECTED)
            onError(activity.getString(R.string.purchase_error_connecting))
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                ))
                .build()

            val (billingResult, productDetailsList) = billingClient!!.queryProductDetails(params)

            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK || productDetailsList.isNullOrEmpty()) {
                Log.e(TAG, "Product query failed for $productId: ${billingResult.debugMessage}")
                AnalyticsManager.logPurchaseFlowResult(productId, "error", billingResult.responseCode)
                activity.runOnUiThread { onError(activity.getString(R.string.purchase_error_product_unavailable)) }
                return@launch
            }

            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetailsList[0])
                        .build()
                ))
                .build()

            activity.runOnUiThread {
                val launch = billingClient?.launchBillingFlow(activity, flowParams)
                // A sheet that fails to open never reaches the purchases listener.
                if (launch != null && launch.responseCode != BillingClient.BillingResponseCode.OK) {
                    AnalyticsManager.logPurchaseFlowResult(productId, "error", launch.responseCode)
                }
            }
        }
    }

    /** Analytics only: maps a purchases-listener result to purchase_flow_result. */
    private fun logFlowResult(result: BillingResult) {
        val productId = lastFlowProductId ?: return
        lastFlowProductId = null
        val outcome = when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> "success"
            BillingClient.BillingResponseCode.USER_CANCELED -> "cancel"
            else -> "error"
        }
        AnalyticsManager.logPurchaseFlowResult(productId, outcome, result.responseCode)
    }

    /**
     * Launch the Google Play purchase sheet for unlimited downloads.
     * [onError] is called on the main thread if the flow cannot start.
     */
    fun launchDownloadsPurchaseFlow(activity: Activity, onError: (String) -> Unit) {
        if (isUnlimitedDownloads) {
            onError(activity.getString(R.string.purchase_already_unlimited_downloads))
            return
        }
        launchFlow(activity, PRODUCT_ID_DOWNLOADS, onError)
    }

    /**
     * Launch the Google Play purchase sheet for removing ads.
     * [onError] is called on the main thread if the flow cannot start.
     */
    fun launchPurchaseFlow(activity: Activity, onError: (String) -> Unit) {
        if (isAdFree) {
            onError(activity.getString(R.string.purchase_already_ad_free))
            return
        }
        launchFlow(activity, PRODUCT_ID, onError)
    }

    /**
     * Launch the Google Play purchase sheet for a developer tip.
     * Tips are consumable and unlock nothing — see [handlePurchase].
     * [onError] is called on the main thread if the flow cannot start.
     */
    fun launchTipFlow(activity: Activity, productId: String, onError: (String) -> Unit) {
        if (productId !in TIP_PRODUCT_IDS) {
            Log.e(TAG, "launchTipFlow called with non-tip product: $productId")
            onError(activity.getString(R.string.purchase_error_not_available))
            return
        }
        launchFlow(activity, productId, onError)
    }
}
