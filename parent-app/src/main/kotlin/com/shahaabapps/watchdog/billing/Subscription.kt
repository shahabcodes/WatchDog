package com.shahaabapps.watchdog.billing

import android.content.Context
import android.content.pm.ApplicationInfo
import android.provider.Settings

/** What Google Play says about this Google account's Watch Dog subscription. */
enum class SubStatus { ACTIVE, NONE, UNKNOWN }

object Subscription {
    /** The subscription's product id in the Play Console. */
    const val PRODUCT_ID = "watchdog_family"

    /** Where the person manages or cancels it. */
    const val MANAGE_URL = "https://play.google.com/store/account/subscriptions?sku=$PRODUCT_ID&package=com.shahaabapps.watchdog"

    /**
     * Whether Watch Dog is locked behind the subscribe screen. Shield is never
     * affected: the rules already set keep applying on the child's phone.
     *
     * @param required the build asks for a subscription (the Play Store build).
     * @param status what Play says now.
     * @param lastKnown what Play said the last time it answered, if ever.
     */
    fun locked(required: Boolean, status: SubStatus, lastKnown: SubStatus?): Boolean = when {
        !required -> false
        status == SubStatus.ACTIVE -> false
        status == SubStatus.NONE -> true
        // Play didn't answer (offline, no Play Store): go by its last answer, and
        // don't lock someone it has never answered for.
        else -> lastKnown == SubStatus.NONE
    }
}

/**
 * Test hook, honoured by debuggable builds only: the e2e suite sets what Play
 * "says" (`adb shell settings put global watchdog_debug_subscription none|active`).
 */
internal object SubscriptionDebug {
    private const val KEY = "watchdog_debug_subscription"

    fun forced(context: Context): SubStatus? {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return null
        return when (runCatching { Settings.Global.getString(context.contentResolver, KEY) }.getOrNull()) {
            "active" -> SubStatus.ACTIVE
            "none" -> SubStatus.NONE
            else -> null
        }
    }
}
