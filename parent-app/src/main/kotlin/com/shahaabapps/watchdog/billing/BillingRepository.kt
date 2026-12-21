package com.shahaabapps.watchdog.billing

import android.app.Activity
import android.content.Context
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
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.shahaabapps.core.common.Diag
import com.shahaabapps.watchdog.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * The Watch Dog subscription through Google Play Billing. Does nothing in a
 * build that doesn't require a subscription (the APKs from GitHub).
 */
@Singleton
class BillingRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs get() = context.getSharedPreferences("subscription", Context.MODE_PRIVATE)
    private val connecting = Mutex()

    private val _status = MutableStateFlow(SubStatus.UNKNOWN)
    val status: StateFlow<SubStatus> = _status.asStateFlow()

    /** The price as Play shows it ("$4.99"), once known. */
    private val _price = MutableStateFlow<String?>(null)
    val price: StateFlow<String?> = _price.asStateFlow()

    val required: Boolean get() = BuildConfig.SUBSCRIPTION_REQUIRED

    @Volatile private var product: ProductDetails? = null

    private val client: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener(PurchasesUpdatedListener { result, purchases -> onPurchases(result, purchases) })
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
    }

    /** What Play said the last time it answered, if ever. */
    fun lastKnown(): SubStatus? =
        prefs.getString(KEY_LAST, null)?.let { name -> SubStatus.entries.firstOrNull { it.name == name } }

    fun locked(status: SubStatus): Boolean = Subscription.locked(required, status, lastKnown())

    /** Asks Play again: on start, on return to the app, and for "Restore". */
    suspend fun refresh() {
        if (!required) return
        SubscriptionDebug.forced(context)?.let { publish(it); return }
        if (!connect()) { publish(SubStatus.UNKNOWN); return }
        val result = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build(),
        )
        if (result.billingResult.responseCode != BillingResponseCode.OK) {
            Diag.warn("billing", "purchases query failed: ${result.billingResult.responseCode}")
            publish(SubStatus.UNKNOWN)
            return
        }
        val owned = result.purchasesList.filter { Subscription.PRODUCT_ID in it.products && paid(it) }
        owned.forEach { acknowledge(it) }
        publish(if (owned.isEmpty()) SubStatus.NONE else SubStatus.ACTIVE)
        if (product == null) loadProduct()
    }

    /** Opens Play's purchase sheet. False when it couldn't (no product, no Play Store). */
    suspend fun subscribe(activity: Activity, accountId: String?): Boolean {
        if (!connect()) return false
        val details = product ?: loadProduct() ?: return false
        val offer = details.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: return false
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offer)
                        .build(),
                ),
            )
            // A one-way hash, so the purchase can later be matched to the account on the server.
            .apply { accountId?.let { setObfuscatedAccountId(sha256(it)) } }
            .build()
        return client.launchBillingFlow(activity, params).responseCode == BillingResponseCode.OK
    }

    private fun onPurchases(result: BillingResult, purchases: List<Purchase>?) {
        if (result.responseCode != BillingResponseCode.OK || purchases == null) return
        scope.launch { refresh() }
    }

    private fun paid(purchase: Purchase) = purchase.purchaseState == Purchase.PurchaseState.PURCHASED

    // Play refunds a subscription that isn't acknowledged within three days.
    private suspend fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        runCatching {
            client.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
            )
        }
    }

    private suspend fun loadProduct(): ProductDetails? {
        val result = runCatching {
            client.queryProductDetails(
                QueryProductDetailsParams.newBuilder()
                    .setProductList(
                        listOf(
                            QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(Subscription.PRODUCT_ID)
                                .setProductType(ProductType.SUBS)
                                .build(),
                        ),
                    )
                    .build(),
            )
        }.getOrNull() ?: return null
        val details = result.productDetailsList?.firstOrNull() ?: return null
        product = details
        _price.value = details.subscriptionOfferDetails?.firstOrNull()
            ?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
        return details
    }

    private fun publish(status: SubStatus) {
        if (status != SubStatus.UNKNOWN) prefs.edit().putString(KEY_LAST, status.name).apply()
        _status.value = status
    }

    private suspend fun connect(): Boolean = connecting.withLock {
        if (client.isReady) return@withLock true
        suspendCancellableCoroutine { cont ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(result.responseCode == BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {
                    if (cont.isActive) cont.resume(false)
                }
            })
        }
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val KEY_LAST = "lastKnown"
    }
}
