package com.shahaabapps.watchdog.feature.quicksetup

/**
 * "Set the first rules" was pressed on the connected screen: the child whose
 * Rules page should open Quick setup by itself, once. Rules clears it when it
 * has, or when that child turns out to have rules already.
 */
internal object QuickSetupAsk {
    @Volatile
    var childId: String? = null
}
