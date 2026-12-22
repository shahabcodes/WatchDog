package com.shahaabapps.watchdog.feature.childlocks

import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.childlock.ChildLockRepository
import com.shahaabapps.core.model.ChildLocks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/** How long reading one phone's restrictions may take before it is skipped. */
private const val ONE_READ_MS = 8_000L

/**
 * The set hours a child added to an app in Shield ([ChildLocks.setHours]). They
 * run beside the parent's own hours, so "remove the set hours" has to remove
 * them too, on every phone of the child, or the app stays closed at those times.
 */
class PhoneHours @Inject constructor(
    private val kids: KidDirectory,
    private val childLockRepository: ChildLockRepository,
) {
    /** Removes the phone-added set hours on [packageName]; returns how many were removed. */
    suspend fun remove(childId: String, packageName: String): Int {
        var removed = 0
        kids.phonesOf(childId).forEach { phone ->
            val locks = runCatching { withTimeout(ONE_READ_MS) { childLockRepository.observe(phone).first() } }
                .getOrDefault(emptyList())
            locks.filter { ChildLocks.setHours(it) && it.packageName == packageName }.forEach {
                childLockRepository.remove(phone, it.id)
                removed++
            }
        }
        return removed
    }
}
