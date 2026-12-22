package com.shahaabapps.shield.enforcement

import android.content.Context
import com.shahaabapps.core.firebase.childlock.ChildLockRepository
import com.shahaabapps.core.firebase.childlock.FirebaseChildLockRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.ProtectionSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The rules Shield enforces: the parent's, with the restrictions added on this
 * phone ([ChildLock]) on top, whichever is stricter.
 *
 * The phone's restrictions are kept locally too, so they apply from the first
 * moment (offline, or before Firestore answers) and never drop out while the
 * list reloads. Only a parent can remove one, so a shorter list from the server
 * is a real removal.
 */
@Singleton
class PhoneLocks @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ChildLockRepository,
    private val appRules: AppRulesRepository,
    private val focus: FocusRepository,
    private val installGuard: InstallGuardRepository,
    private val protection: ProtectionRepository,
) {
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** This phone's restrictions: the saved copy first, then live. */
    fun locks(childId: String): Flow<List<ChildLock>> = flow {
        emit(cached(childId))
        repository.observe(childId).onEach { save(childId, it) }.collect { emit(it) }
    }.distinctUntilChanged()

    fun appRules(childId: String): Flow<List<AppRule>> =
        combine(appRules.observeAppRules(childId), locks(childId), ChildLocks::applyToRules)

    /** The parent's own rules, without this phone's restrictions (for telling what a parent changed). */
    fun parentRules(childId: String): Flow<List<AppRule>> = appRules.observeAppRules(childId)

    /** The parent's own focus times, without this phone's. */
    fun parentFocus(childId: String): Flow<FocusSettings> = focus.observe(childId)

    fun focus(childId: String): Flow<FocusSettings> =
        combine(focus.observe(childId), locks(childId), ChildLocks::applyToFocus)

    fun installGuard(childId: String): Flow<InstallGuard> =
        combine(installGuard.observe(childId), locks(childId), ChildLocks::applyToGuard)

    fun protection(childId: String): Flow<ProtectionSettings> =
        combine(protection.observe(childId), locks(childId), ChildLocks::applyToProtection)

    /** Server-confirmed parent settings (see [ProtectionRepository.observeConfirmed]). */
    fun protectionConfirmed(childId: String): Flow<ProtectionSettings> =
        combine(protection.observeConfirmed(childId), locks(childId), ChildLocks::applyToProtection)

    private fun cached(childId: String): List<ChildLock> = runCatching {
        val arr = JSONArray(prefs.getString(childId, null) ?: return emptyList())
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            FirebaseChildLockRepository.decode(o.getString("id"), o.getJSONObject("lock"), o.optLong("at"))
        }
    }.getOrDefault(emptyList())

    private fun save(childId: String, locks: List<ChildLock>) {
        val arr = JSONArray()
        locks.forEach {
            arr.put(JSONObject().put("id", it.id).put("at", it.createdAtMillis).put("lock", FirebaseChildLockRepository.encode(it)))
        }
        prefs.edit().putString(childId, arr.toString()).apply()
    }

    private companion object {
        const val PREFS = "phone_locks"
    }
}
