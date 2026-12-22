package com.shahaabapps.core.firebase.rules

import android.content.Context
import android.os.SystemClock
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.firebase.listenFlow
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.DayTime
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.TimeWindow
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import javax.inject.Inject

class FirebaseAppRulesRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val e2ee: E2eeManager,
    private val authRepository: AuthRepository,
    private val kids: KidDirectory,
    @ApplicationContext private val context: Context,
) : AppRulesRepository {

    override fun observeAppRules(childId: String): Flow<List<AppRule>> =
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            listenFlow {
                val registration = appRulesCollection(childId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error); return@addSnapshotListener
                        }
                        // Dedupe by package: a rule may briefly exist both as a legacy
                        // plaintext-id doc and as the new hashed-id encrypted doc.
                        val rules = snapshot?.documents?.mapNotNull { it.toAppRule(childId, viewerUid) }.orEmpty()
                            .associateBy { it.packageName }.values.toList()
                        trySend(rules)
                    }
                awaitClose { registration.remove() }
            }
        }

    override suspend fun saveAppRule(childId: String, rule: AppRule, shared: Boolean): AppResult<Unit> =
        kids.fanOut(childId, shared) { saveOne(it, rule) }

    private suspend fun saveOne(childId: String, rule: AppRule): AppResult<Unit> =
        runCatchingResult {
            Diag.action("rules.saveAppRule", "childId=$childId")
            // The rule's package, label, limits and schedule are sensitive. Seal them
            // and store under a HASHED doc id so the package name isn't in the path
            // either. updatedAtMillis stays plaintext (a non-sensitive timestamp the
            // child compares when overriding a grant). Plaintext fallback (legacy id)
            // when the key isn't ready.
            val uid = authRepository.currentUserIdOrNull()
            val json = JSONObject()
                .put("p", rule.packageName)
                .put("l", rule.appLabel)
                .put("dl", rule.dailyLimitMinutes ?: -1)
                .put("b", rule.blocked)
                .put("w", rule.watchEverySeconds)
                .put("sb", rule.scheduleBlocks)
                .also { putScreenRules(it, rule) }
                .put(
                    "sch",
                    JSONArray().apply {
                        rule.schedule.forEach { w ->
                            put(
                                JSONObject()
                                    .put("s", w.startMinuteOfDay)
                                    .put("e", w.endMinuteOfDay)
                                    .put("d", JSONArray(w.daysOfWeek.sorted())),
                            )
                        }
                    },
                )
                .toString()
            val sealed = e2ee.sealString(childId, uid, json, slot = "appRules/${ruleDocId(rule.packageName)}")
            if (sealed != null) {
                appRulesCollection(childId).document(ruleDocId(rule.packageName)).set(
                    mapOf("e" to sealed, "enc" to true, "updatedAtMillis" to System.currentTimeMillis()),
                ).await()
                // Remove any legacy plaintext doc keyed by the raw package name.
                runCatching { appRulesCollection(childId).document(rule.packageName).delete().await() }
            } else {
                appRulesCollection(childId).document(rule.packageName).set(
                    mapOf(
                        "packageName" to rule.packageName,
                        "appLabel" to rule.appLabel,
                        "dailyLimitMinutes" to rule.dailyLimitMinutes,
                        "blocked" to rule.blocked,
                        "watchEverySeconds" to rule.watchEverySeconds,
                        "scheduleBlocks" to rule.scheduleBlocks,
                        "updatedAtMillis" to System.currentTimeMillis(),
                        "schedule" to rule.schedule.map { window ->
                            mapOf(
                                "startMinuteOfDay" to window.startMinuteOfDay,
                                "endMinuteOfDay" to window.endMinuteOfDay,
                                "daysOfWeek" to window.daysOfWeek.toList(),
                            )
                        },
                    ) + plainScreenRules(rule),
                ).await()
            }
        }

    override suspend fun deleteAppRule(childId: String, packageName: String, shared: Boolean): AppResult<Unit> =
        kids.fanOut(childId, shared) { deleteOne(it, packageName) }

    private suspend fun deleteOne(childId: String, packageName: String): AppResult<Unit> =
        runCatchingResult {
            Diag.action("rules.deleteAppRule", "childId=$childId")
            // Delete both the hashed and any legacy plaintext-id doc for this package.
            runCatching { appRulesCollection(childId).document(ruleDocId(packageName)).delete().await() }
            runCatching { appRulesCollection(childId).document(packageName).delete().await() }
            Unit
        }

    override suspend fun reencryptPlaintext(childId: String) {
        val viewerUid = authRepository.currentUserIdOrNull()
        runCatching {
            val snap = appRulesCollection(childId).get().await()
            snap.documents.forEach { doc ->
                if (doc.getBoolean("enc") == true) return@forEach
                val rule = doc.toAppRule(childId, viewerUid) ?: return@forEach
                // Re-save: writes the sealed rule under the hashed id and deletes the
                // legacy plaintext-id doc.
                saveOne(childId, rule)
            }
        }
    }

    /** Stable, non-reversible document id for a rule so the package isn't in the path. */
    private fun ruleDocId(packageName: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(packageName.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    override suspend fun reportInstalledApps(
        childId: String,
        apps: List<InstalledApp>,
    ): AppResult<Unit> = runCatchingResult {
        // The app list (names + icons) reveals exactly what's on the child's phone,
        // so E2E-encrypt the whole payload; only the parent/child apps read it. Fall
        // back to plaintext if the key isn't ready yet.
        val uid = authRepository.currentUserIdOrNull()
        val json = InstalledAppsCache.encode(apps)
        val sealed = e2ee.sealString(childId, uid, json, slot = "inventory/installed")
        val data: Map<String, Any> = if (sealed != null) {
            mapOf("e" to sealed, "enc" to true, "updatedAtMillis" to System.currentTimeMillis())
        } else {
            mapOf(
                "apps" to apps.map { app ->
                    buildMap<String, Any> {
                        put("packageName", app.packageName)
                        put("label", app.label)
                        app.icon?.let { put("icon", it) }
                        put("installedAt", app.installedAtMillis)
                        if (app.preinstalled) put("sys", true)
                    }
                },
                "updatedAtMillis" to System.currentTimeMillis(),
            )
        }
        firestore.collection(COLLECTION_CHILDREN)
            .document(childId)
            .collection(COLLECTION_INVENTORY)
            .document(DOC_INSTALLED)
            .set(data)
            .await()
    }

    /**
     * The child's apps: this phone's saved copy at once (after a cold start the list
     * otherwise waited for Firebase, the child's key and a decrypt of every icon),
     * then Firebase's. Decrypting runs off the main thread. A read that can't be
     * decrypted yet, or fails, keeps what's shown instead of an empty list.
     */
    override fun observeInstalledApps(childId: String): Flow<List<InstalledApp>> = channelFlow {
        val started = SystemClock.elapsedRealtime()
        val viewer = authRepository.currentUserIdOrNull()
        val saved = withContext(Dispatchers.IO) { InstalledAppsCache.read(context, viewer, childId) }
        if (saved != null) {
            send(saved)
            Diag.info("timing", "apps from phone copy n=${saved.size} in ${SystemClock.elapsedRealtime() - started}ms")
        }
        var first = true
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            callbackFlow {
                val registration = firestore.collection(COLLECTION_CHILDREN)
                    .document(childId)
                    .collection(COLLECTION_INVENTORY)
                    .document(DOC_INSTALLED)
                    .addSnapshotListener(DECODE_EXECUTOR) { snapshot, error ->
                        if (error != null || snapshot == null) {
                            Diag.warn("apps", "installed apps read failed child=$childId", error)
                            return@addSnapshotListener
                        }
                        val decodeStart = SystemClock.elapsedRealtime()
                        val apps = snapshot.toInstalledApps(childId, viewerUid) ?: return@addSnapshotListener
                        trySend(Read(apps, snapshot.metadata.isFromCache, SystemClock.elapsedRealtime() - decodeStart))
                    }
                awaitClose { registration.remove() }
            }
        }.collect { read ->
            if (first) {
                first = false
                Diag.info(
                    "timing",
                    "apps from ${if (read.fromCache) "firebase cache" else "server"} n=${read.apps.size} " +
                        "decrypt=${read.decodeMs}ms after ${SystemClock.elapsedRealtime() - started}ms",
                )
            }
            send(read.apps)
            if (!read.fromCache) withContext(Dispatchers.IO) { InstalledAppsCache.write(context, viewer, childId, read.apps) }
        }
    }.distinctUntilChanged()

    private class Read(val apps: List<InstalledApp>, val fromCache: Boolean, val decodeMs: Long)

    /** The apps in this snapshot; null when they can't be decrypted (yet). */
    private fun DocumentSnapshot.toInstalledApps(childId: String, viewerUid: String?): List<InstalledApp>? {
        if (!exists()) return emptyList()
        val sealed = getString("e")
        if (getBoolean("enc") == true && sealed != null) {
            val json = e2ee.openStringCached(childId, viewerUid, sealed, slot = "inventory/$id") ?: return null
            return runCatching { InstalledAppsCache.decode(json) }.getOrNull()
        }
        @Suppress("UNCHECKED_CAST")
        return (get("apps") as? List<Map<String, Any?>>).orEmpty().map {
            InstalledApp(
                packageName = it["packageName"] as? String ?: "",
                label = it["label"] as? String ?: "",
                icon = it["icon"] as? String,
                installedAtMillis = (it["installedAt"] as? Number)?.toLong() ?: 0L,
                preinstalled = it["sys"] == true,
            )
        }
    }

    private fun appRulesCollection(childId: String) =
        firestore.collection(COLLECTION_CHILDREN).document(childId).collection(COLLECTION_APP_RULES)

    private fun DocumentSnapshot.toAppRule(childId: String, viewerUid: String?): AppRule? {
        val updatedAt = (get("updatedAtMillis") as? Long) ?: 0L
        val sealed = getString("e")
        if (getBoolean("enc") == true && sealed != null) {
            val json = e2ee.openStringCached(childId, viewerUid, sealed, slot = "appRules/$id")
                ?.let { JSONObject(it) } ?: return null
            return sealedAppRule(json, updatedAt)
        }
        return plainAppRule(updatedAt)
    }

    private fun sealedAppRule(json: JSONObject, updatedAt: Long): AppRule {
        val schArr = json.optJSONArray("sch")
        val schedule = if (schArr == null) emptyList() else (0 until schArr.length()).map { i ->
            val w = schArr.getJSONObject(i)
            val d = w.optJSONArray("d")
            val days = if (d == null) IsoDays.ALL
            else (0 until d.length()).map { d.getInt(it) }.toSet()
            TimeWindow(
                startMinuteOfDay = w.optInt("s", 0),
                endMinuteOfDay = w.optInt("e", DayTime.MINUTES_PER_DAY),
                daysOfWeek = days,
            )
        }
        return AppRule(
            packageName = json.optString("p"),
            appLabel = json.optString("l"),
            dailyLimitMinutes = json.optInt("dl", -1).takeIf { it >= 0 },
            schedule = schedule,
            blocked = json.optBoolean("b", false),
            updatedAtMillis = updatedAt,
            watchEverySeconds = json.optInt("w", 0).coerceAtLeast(0),
            scheduleBlocks = json.optBoolean("sb", false),
            noFloating = json.optBoolean("nf", false),
            checkPictures = json.optBoolean("cp", false),
            pictureLevel = PictureCheck.level(json.optInt("pl", PictureCheck.EXPLICIT)),
            pictureHoldMinutes = PictureCheck.hold(json.optInt("ph", PictureCheck.DEFAULT_HOLD)),
            closeWhenHidden = json.optBoolean("ch", false),
        )
    }

    /** The floating player, picture check and hidden screen settings of a sealed rule. */
    private fun putScreenRules(json: JSONObject, rule: AppRule) {
        json.put("nf", rule.noFloating)
            .put("cp", rule.checkPictures)
            .put("pl", rule.pictureLevel)
            .put("ph", rule.pictureHoldMinutes)
            .put("ch", rule.closeWhenHidden)
    }

    /** The same settings of a plaintext rule. */
    private fun plainScreenRules(rule: AppRule): Map<String, Any> = mapOf(
        "noFloating" to rule.noFloating,
        "checkPictures" to rule.checkPictures,
        "pictureLevel" to rule.pictureLevel,
        "pictureHoldMinutes" to rule.pictureHoldMinutes,
        "closeWhenHidden" to rule.closeWhenHidden,
    )

    private fun DocumentSnapshot.withScreenRules(rule: AppRule): AppRule = rule.copy(
        noFloating = getBoolean("noFloating") ?: false,
        checkPictures = getBoolean("checkPictures") ?: false,
        pictureLevel = PictureCheck.level(getLong("pictureLevel")?.toInt() ?: PictureCheck.EXPLICIT),
        pictureHoldMinutes = PictureCheck.hold(getLong("pictureHoldMinutes")?.toInt() ?: PictureCheck.DEFAULT_HOLD),
        closeWhenHidden = getBoolean("closeWhenHidden") ?: false,
    )

    private fun DocumentSnapshot.plainAppRule(updatedAt: Long): AppRule {
        @Suppress("UNCHECKED_CAST")
        val scheduleRaw = get("schedule") as? List<Map<String, Any?>> ?: emptyList()
        val schedule = scheduleRaw.map { window ->
            @Suppress("UNCHECKED_CAST")
            val days = (window["daysOfWeek"] as? List<Long>)?.map { it.toInt() }?.toSet()
                ?: IsoDays.ALL
            TimeWindow(
                startMinuteOfDay = (window["startMinuteOfDay"] as? Long)?.toInt() ?: 0,
                endMinuteOfDay = (window["endMinuteOfDay"] as? Long)?.toInt() ?: DayTime.MINUTES_PER_DAY,
                daysOfWeek = days,
            )
        }
        val rule = AppRule(
            packageName = getString("packageName") ?: id,
            appLabel = getString("appLabel") ?: "",
            dailyLimitMinutes = (get("dailyLimitMinutes") as? Long)?.toInt(),
            schedule = schedule,
            blocked = getBoolean("blocked") ?: false,
            updatedAtMillis = updatedAt,
            watchEverySeconds = (get("watchEverySeconds") as? Long)?.toInt()?.coerceAtLeast(0) ?: 0,
            scheduleBlocks = getBoolean("scheduleBlocks") ?: false,
        )
        return withScreenRules(rule)
    }

    private companion object {
        const val COLLECTION_CHILDREN = "children"
        const val COLLECTION_APP_RULES = "appRules"
        const val COLLECTION_INVENTORY = "inventory"
        const val DOC_INSTALLED = "installed"

        /** Snapshot callbacks for the app list run here: decrypting every icon blocked drawing. */
        private val DECODE_EXECUTOR = Dispatchers.Default.asExecutor()
    }
}
