package com.shahaabapps.shield.enforcement

import android.os.SystemClock
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.usage.UsageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Today's screen time goes to the parent about once a minute while it
 * changes. It used to go only when the child opened Shield, so the parent's
 * Apps screen could sit at 0m all day.
 */
internal class UsageReporter(
    private val scope: CoroutineScope,
    private val authRepository: AuthRepository,
    private val usageTracker: UsageTracker,
    private val usageRepository: UsageRepository,
) {
    private var usageSentAt = 0L
    private var usageSent: Pair<String, Map<String, Int>>? = null

    fun sendIfChanged() {
        val now = SystemClock.elapsedRealtime()
        if (usageSentAt != 0L && now - usageSentAt < USAGE_SEND_MS) return
        val childId = authRepository.currentUserIdOrNull() ?: return
        usageSentAt = now
        scope.launch(Dispatchers.IO) {
            runCatching {
                val day = ChildZone.today().toString()
                val usage = usageTracker.todayUsageByPackage()
                if (usage.isEmpty() || usageSent == day to usage) return@runCatching
                if (usageRepository.reportUsage(childId, day, usage) is AppResult.Success) {
                    usageSent = day to usage
                }
            }
        }
    }

    private companion object {
        const val USAGE_SEND_MS = 60_000L
    }
}
