package com.shahaabapps.core.firebase.child

/**
 * Which answers about a parent's linked children to believe. The phone's saved copy
 * is empty in a fresh process that hasn't synced (or after the cache was cleared),
 * which isn't the same as "no children": only the server can say that.
 */
internal object LinkedChildrenGate {
    fun trust(count: Int, fromCache: Boolean): Boolean = count > 0 || !fromCache
}
