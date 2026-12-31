package com.shahaabapps.core.firebase.child

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.model.DevicePermissions
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/** A battery level worth reporting (0 means unknown). */
private val VALID_PERCENT = 1..100

/**
 * Shield's writes to its own `device` status: the presence heartbeat, battery
 * stats and permissions. The details are sealed end-to-end when possible;
 * plaintext is written only before key exchange completes.
 */
internal class ChildDeviceStatus(
    private val e2ee: E2eeManager,
    private val children: () -> CollectionReference,
) {
    suspend fun heartbeat(
        childId: String,
        model: String,
        batteryPercent: Int,
        charging: Boolean,
        drainPerHour: Double,
        temperatureTenthsC: Int,
    ): AppResult<Unit> =
        runCatchingResult {
            // online + lastSeenMillis stay plaintext (the parent derives online/offline
            // from the timestamp's freshness). The rest (model, battery, temperature)
            // is E2E-encrypted; only the parent/child apps read it, no Cloud Function does.
            val secret = JSONObject()
                .put("m", model)
                .put("bp", if (batteryPercent in VALID_PERCENT) batteryPercent else 0)
                .put("ch", charging)
                .put("dr", if (drainPerHour > 0.0) drainPerHour else 0.0)
                .put("tc", if (temperatureTenthsC > 0) temperatureTenthsC else 0)
                .toString()
            val sealed = e2ee.sealString(childId, childId, secret, slot = "device/hb")
            val device = buildMap<String, Any> {
                put("online", true)
                put("lastSeenMillis", System.currentTimeMillis())
                if (sealed != null) {
                    put("hb", sealed)
                    put("hbEnc", true)
                    // Remove any legacy plaintext fields left by pre-encryption writes.
                    put("model", FieldValue.delete())
                    put("batteryPercent", FieldValue.delete())
                    put("charging", FieldValue.delete())
                    put("batteryDrainPerHour", FieldValue.delete())
                    put("temperatureTenthsC", FieldValue.delete())
                } else {
                    put("model", model)
                    if (batteryPercent in VALID_PERCENT) put("batteryPercent", batteryPercent)
                    put("charging", charging)
                    if (drainPerHour > 0.0) put("batteryDrainPerHour", drainPerHour)
                    if (temperatureTenthsC > 0) put("temperatureTenthsC", temperatureTenthsC)
                }
            }
            children().document(childId).set(
                mapOf(
                    FirebaseChildRepository.FIELD_DEVICE to device,
                    // Publish whether this child is currently encrypting (all linked
                    // parents wrapped), so security rules can reject plaintext writes
                    // to E2EE collections once active (anti-downgrade). Tracks current
                    // readiness so a just-linked parent in the wrap window isn't blocked.
                    "encActive" to e2ee.childEncryptionReady,
                ),
                SetOptions.merge(),
            ).await()
        }

    suspend fun updateBatteryStats(childId: String, stats: BatteryStats): AppResult<Unit> =
        runCatchingResult {
            val json = JSONObject()
                .put("s", stats.lastChargeStartMillis)
                .put("e", stats.lastChargeEndMillis)
                .put("f", stats.lastChargeFromPercent)
                .put("tp", stats.lastChargeToPercent)
                .put("h", JSONArray().apply {
                    stats.hourly.forEach { put(JSONObject().put("t", it.atMillis).put("p", it.percent).put("c", it.tempTenthsC)) }
                })
                .put("th", JSONArray().apply {
                    stats.temperatureHistory.forEach { put(JSONObject().put("t", it.atMillis).put("c", it.tempTenthsC)) }
                })
                .toString()
            val sealed = e2ee.sealString(childId, childId, json, slot = "device/stats")
            val deviceMap: Map<String, Any> = if (sealed != null) {
                mapOf("statsE" to sealed, "statsEnc" to true, "batteryStats" to FieldValue.delete())
            } else {
                mapOf(
                    "batteryStats" to mapOf(
                        "lastChargeStartMillis" to stats.lastChargeStartMillis,
                        "lastChargeEndMillis" to stats.lastChargeEndMillis,
                        "lastChargeFromPercent" to stats.lastChargeFromPercent,
                        "lastChargeToPercent" to stats.lastChargeToPercent,
                        "hourly" to stats.hourly.map { mapOf("t" to it.atMillis, "p" to it.percent, "c" to it.tempTenthsC) },
                        "tempHistory" to stats.temperatureHistory.map { mapOf("t" to it.atMillis, "c" to it.tempTenthsC) },
                    ),
                )
            }
            children().document(childId).set(
                mapOf(FirebaseChildRepository.FIELD_DEVICE to deviceMap),
                SetOptions.merge(),
            ).await()
        }

    /** The facts shown to the parent only. Unknown removes the stored value, so an old answer is not shown as today's. */
    private fun plainFacts(permissions: DevicePermissions): Map<String, Any> = mapOf(
        DeviceFactFields.STARTS_ON_BOOT to (permissions.startsOnBoot ?: FieldValue.delete()),
        DeviceFactFields.DEVICE_KIND to (permissions.deviceKind?.wire ?: FieldValue.delete()),
        DeviceFactFields.LAST_USED to (permissions.lastUsedMillis ?: FieldValue.delete()),
    )

    suspend fun updatePermissions(childId: String, permissions: DevicePermissions): AppResult<Unit> =
        runCatchingResult {
            val json = JSONObject()
                .put("location", permissions.location)
                .put("locationAlways", permissions.locationAlways)
                .put("accessibility", permissions.accessibility)
                .put("usageAccess", permissions.usageAccess)
                .put("notifications", permissions.notifications)
                .put("batteryUnrestricted", permissions.batteryUnrestricted)
                .put("fullScreenAlarm", permissions.fullScreenAlarm)
                .put("storageAccess", permissions.storageAccess)
                .put("powerSaveMode", permissions.powerSaveMode)
                .put("locationServicesOff", permissions.locationServicesOff)
                .put("backgroundRestricted", permissions.backgroundRestricted)
                .put("reportedAtMillis", permissions.reportedAtMillis)
                // Shown to the parent only. Left out when unknown (JSONObject drops a null value),
                // so the parent shows nothing rather than "off".
                .put(DeviceFactFields.STARTS_ON_BOOT, permissions.startsOnBoot)
                .put(DeviceFactFields.DEVICE_KIND, permissions.deviceKind?.wire)
                .put(DeviceFactFields.LAST_USED, permissions.lastUsedMillis)
                .toString()
            val sealed = e2ee.sealString(childId, childId, json, slot = "device/perms")
            // Plaintext on/off flags for the tamper-alert Cloud Function, which
            // can't decrypt permsE: just whether each protection is on.
            val guard = mapOf(
                "accessibility" to permissions.accessibility,
                "usageAccess" to permissions.usageAccess,
                "admin" to permissions.adminActive,
                "clockOk" to permissions.clockOk,
                "gpsGenuine" to permissions.gpsGenuine,
                "parentKeysOk" to permissions.parentKeysOk,
                "adbOff" to permissions.adbOff,
                // This Shield reads payloads bound to their document (slot).
                "aad2" to true,
                "tz" to permissions.phoneZone,
                "homeTz" to permissions.homeZone,
                // Which Shield is installed: the server tells the parent when the
                // version or the signing key changes (functions/lib/update.js).
                "ver" to permissions.appVersion,
                "vn" to permissions.appVersionName,
                "sig" to permissions.signer,
                "rc" to permissions.restrictionChange,
            )
            val deviceMap: Map<String, Any> = if (sealed != null) {
                mapOf("permsE" to sealed, "permsEnc" to true, "permissions" to FieldValue.delete(), "guard" to guard)
            } else {
                mapOf(
                    "guard" to guard,
                    "permissions" to mapOf(
                        "location" to permissions.location,
                        "locationAlways" to permissions.locationAlways,
                        "accessibility" to permissions.accessibility,
                        "usageAccess" to permissions.usageAccess,
                        "notifications" to permissions.notifications,
                        "batteryUnrestricted" to permissions.batteryUnrestricted,
                        "fullScreenAlarm" to permissions.fullScreenAlarm,
                        "storageAccess" to permissions.storageAccess,
                        "powerSaveMode" to permissions.powerSaveMode,
                        "locationServicesOff" to permissions.locationServicesOff,
                        "backgroundRestricted" to permissions.backgroundRestricted,
                        "reportedAtMillis" to permissions.reportedAtMillis,
                    ) + plainFacts(permissions),
                )
            }
            children().document(childId).set(mapOf(FirebaseChildRepository.FIELD_DEVICE to deviceMap), SetOptions.merge()).await()
        }
}
