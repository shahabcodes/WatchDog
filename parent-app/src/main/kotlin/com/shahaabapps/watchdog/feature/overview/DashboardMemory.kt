package com.shahaabapps.watchdog.feature.overview

import android.content.Context
import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.model.ChildLocation
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** The saved place the child is in: [name] is null when they're outside every one. */
data class PlaceNow(val name: String?)

/**
 * What each child's Dashboard last showed, for as long as the app runs. A
 * Dashboard built again (the tabs rebuilt, the child switched back) starts from
 * this and updates live, instead of "Finding …" until every listener answers.
 * Memory only; [DashboardStore] keeps a copy on the phone for the next start.
 * Cleared on sign-out.
 */
internal object DashboardMemory {
    private val states = ConcurrentHashMap<String, OverviewUiState>()
    private val locations = ConcurrentHashMap<String, ChildLocation>()
    private val places = ConcurrentHashMap<String, PlaceNow>()

    fun state(childId: String): OverviewUiState? = states[childId]
    fun location(childId: String): ChildLocation? = locations[childId]

    /** Where the child was last known to be, or null when the places haven't answered yet. */
    fun place(childId: String): PlaceNow? = places[childId]

    fun remember(childId: String, state: OverviewUiState) {
        if (!state.loading) states[childId] = state
    }

    fun remember(childId: String, location: ChildLocation?) {
        if (location != null) locations[childId] = location
    }

    fun remember(childId: String, place: PlaceNow?) {
        if (place != null) places[childId] = place
    }

    fun clear() {
        states.clear()
        locations.clear()
        places.clear()
    }
}

/**
 * [DashboardMemory] kept across app starts: the Dashboard opens on what it last
 * showed (each value says how old it is) and updates live, instead of "Loading …"
 * until the key, the phone's copy and the server have all answered.
 *
 * What it holds is end-to-end encrypted in Firebase; here it's sealed with this
 * phone's own key ([DeviceKeyStore.sealFast]) in app-private storage, one file per
 * signed-in parent and child. Cleared on sign-out.
 */
@Singleton
class DashboardStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pending = ConcurrentHashMap<String, Job>()
    private val restored = ConcurrentHashMap.newKeySet<String>()

    private fun dir() = File(context.filesDir, DIR)

    private fun file(viewerUid: String, childId: String) =
        File(dir(), "${viewerUid.filter(Char::isLetterOrDigit)}_${childId.filter(Char::isLetterOrDigit)}.bin")

    /** Fills [DashboardMemory] for [childId] from the phone's copy, once per app run. */
    fun restore(childId: String) {
        if (!restored.add(childId) || DashboardMemory.state(childId) != null) return
        val uid = authRepository.currentUserIdOrNull() ?: return
        runCatching {
            val f = file(uid, childId)
            if (!f.exists()) return
            val saved = DashboardSnapshot.decode(String(DeviceKeyStore(context).openFast(f.readBytes()), Charsets.UTF_8))
            DashboardMemory.remember(childId, saved.state)
            DashboardMemory.remember(childId, saved.location)
            DashboardMemory.remember(childId, saved.place)
        }
    }

    /** Saves what [childId]'s Dashboard shows, a moment after the last change. */
    fun saveSoon(childId: String) {
        val uid = authRepository.currentUserIdOrNull() ?: return
        pending.put(childId, scope.launch {
            delay(SAVE_DELAY_MS)
            val state = DashboardMemory.state(childId) ?: return@launch
            runCatching {
                val json = DashboardSnapshot.encode(state, DashboardMemory.location(childId), DashboardMemory.place(childId))
                val target = file(uid, childId)
                target.parentFile?.mkdirs()
                // Whole-file replace, so a crash mid-write never leaves half a file.
                val tmp = File(target.parentFile, target.name + ".tmp")
                tmp.writeBytes(DeviceKeyStore(context).sealFast(json.toByteArray(Charsets.UTF_8)))
                if (!tmp.renameTo(target)) {
                    target.delete()
                    tmp.renameTo(target)
                }
            }
        })?.cancel()
    }

    /** Forgets every saved Dashboard (on sign-out, so the next account starts clean). */
    fun clear() {
        pending.values.forEach { it.cancel() }
        pending.clear()
        restored.clear()
        runCatching { dir().deleteRecursively() }
    }

    private companion object {
        const val DIR = "dashboard-cache"
        const val SAVE_DELAY_MS = 1_500L
    }
}

/** The saved form of a Dashboard: the plain values only (no permission or battery detail, no icons). */
internal class DashboardSnapshot(val state: OverviewUiState, val location: ChildLocation?, val place: PlaceNow?) {
    companion object {
        fun encode(state: OverviewUiState, location: ChildLocation?, place: PlaceNow?): String = JSONObject()
            .put("name", state.childName)
            .put("screen", state.screenTimeMinutes)
            .put("limited", state.limitedOrBlocked)
            .put("places", state.placesCount)
            .put("battery", state.batteryPercent)
            .put("charging", state.charging)
            .put("seen", state.lastSeenMillis)
            .put("model", state.deviceModel)
            .put("top", JSONArray().apply { state.topApps.forEach { put(JSONObject().put("l", it.label).put("m", it.minutes)) } })
            .apply {
                if (location != null) {
                    put(
                        "loc",
                        JSONObject().put("lat", location.latitude).put("lng", location.longitude)
                            .put("acc", location.accuracyMeters.toDouble()).put("t", location.timestampMillis),
                    )
                }
                if (place != null) put("place", JSONObject().put("n", place.name ?: JSONObject.NULL))
            }
            .toString()

        fun decode(json: String, now: Long = System.currentTimeMillis()): DashboardSnapshot {
            val o = JSONObject(json)
            val seen = o.optLong("seen")
            val top = o.optJSONArray("top") ?: JSONArray()
            val state = OverviewUiState(
                childName = o.optString("name"),
                online = seen > 0 && now - seen < OverviewViewModel.ONLINE_THRESHOLD_MS,
                screenTimeMinutes = o.optInt("screen"),
                limitedOrBlocked = o.optInt("limited"),
                placesCount = o.optInt("places"),
                batteryPercent = o.optInt("battery"),
                charging = o.optBoolean("charging"),
                lastSeenMillis = seen,
                deviceModel = o.optString("model"),
                topApps = (0 until top.length()).map { i ->
                    top.getJSONObject(i).let { AppUsageItem(it.optString("l"), null, it.optInt("m")) }
                },
                loading = false,
            )
            val location = o.optJSONObject("loc")?.let {
                ChildLocation(it.optDouble("lat"), it.optDouble("lng"), it.optDouble("acc").toFloat(), it.optLong("t"))
            }
            val place = o.optJSONObject("place")?.let { PlaceNow(if (it.isNull("n")) null else it.optString("n")) }
            return DashboardSnapshot(state, location, place)
        }
    }
}
