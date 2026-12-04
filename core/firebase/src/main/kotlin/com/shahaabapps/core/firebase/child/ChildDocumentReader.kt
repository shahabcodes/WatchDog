package com.shahaabapps.core.firebase.child

import com.google.firebase.firestore.DocumentSnapshot
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceGuard
import com.shahaabapps.core.model.DeviceInfo
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.model.UserRole
import org.json.JSONObject

/** Reads a `children/{id}` document into a [ChildAccount], opening the sealed device fields. */
internal class ChildDocumentReader(
    private val e2ee: E2eeManager,
    private val kidDirectory: KidDirectory,
) {
    fun toChildAccount(doc: DocumentSnapshot, viewerUid: String?): ChildAccount = doc.readChild(viewerUid)

    private fun DocumentSnapshot.readChild(viewerUid: String?): ChildAccount {
        @Suppress("UNCHECKED_CAST")
        val profileMap = get(FirebaseChildRepository.FIELD_PROFILE) as? Map<String, Any?> ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val linkedParents = get(FirebaseChildRepository.FIELD_LINKED_PARENTS) as? List<String> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val deviceMap = get(FirebaseChildRepository.FIELD_DEVICE) as? Map<String, Any?> ?: emptyMap()

        val kid = KidDirectory.parseKid(this)
        kidDirectory.record(id, kid)
        val device = deviceInfo(id, viewerUid, deviceMap)
        kidDirectory.rememberLabel(id, device.model)
        return ChildAccount(
            childId = id,
            profile = UserProfile(
                id = id,
                // A phone merged into a child goes by that child's name (it kept
                // its own old name, so Leo's merged phone still said "Leo").
                name = kid?.name?.takeIf { it.isNotBlank() } ?: profileMap["name"] as? String ?: "",
                photoUrl = profileMap["photoUrl"] as? String,
                dateOfBirthMillis = profileMap["dateOfBirthMillis"] as? Long,
                role = UserRole.CHILD,
            ),
            pairingCode = getString(FirebaseChildRepository.FIELD_PAIRING_CODE) ?: "",
            linkedParents = linkedParents,
            device = device,
            kid = kid,
        )
    }

    /** Builds DeviceInfo, decrypting the sealed heartbeat/permissions/battery fields. */
    private fun deviceInfo(childId: String, viewerUid: String?, deviceMap: Map<String, Any?>): DeviceInfo {
        val online = deviceMap["online"] as? Boolean ?: false
        val lastSeen = deviceMap["lastSeenMillis"] as? Long ?: 0L

        // Heartbeat (model/battery/charging/drain/temp).
        val hb = (deviceMap["hb"] as? String)?.takeIf { deviceMap["hbEnc"] == true }
            ?.let { e2ee.openStringCached(childId, viewerUid, it, slot = "device/hb") }?.let { JSONObject(it) }
        val model = hb?.optString("m") ?: deviceMap["model"] as? String ?: ""
        val batteryPercent = hb?.optInt("bp") ?: (deviceMap["batteryPercent"] as? Long)?.toInt() ?: 0
        val charging = hb?.optBoolean("ch") ?: deviceMap["charging"] as? Boolean ?: false
        val drain = hb?.optDouble("dr") ?: (deviceMap["batteryDrainPerHour"] as? Number)?.toDouble() ?: 0.0
        val temp = hb?.optInt("tc") ?: (deviceMap["temperatureTenthsC"] as? Long)?.toInt() ?: 0

        // Permissions.
        val permsJson = (deviceMap["permsE"] as? String)?.takeIf { deviceMap["permsEnc"] == true }
            ?.let { e2ee.openStringCached(childId, viewerUid, it, slot = "device/perms") }?.let { JSONObject(it) }
        val permissions = when {
            permsJson != null -> DevicePermissions(
                location = permsJson.optBoolean("location"),
                locationAlways = permsJson.optBoolean("locationAlways"),
                accessibility = permsJson.optBoolean("accessibility"),
                usageAccess = permsJson.optBoolean("usageAccess"),
                notifications = permsJson.optBoolean("notifications"),
                batteryUnrestricted = permsJson.optBoolean("batteryUnrestricted"),
                fullScreenAlarm = permsJson.optBoolean("fullScreenAlarm"),
                storageAccess = permsJson.optBoolean("storageAccess"),
                powerSaveMode = permsJson.optBoolean("powerSaveMode"),
                locationServicesOff = permsJson.optBoolean("locationServicesOff"),
                backgroundRestricted = permsJson.optBoolean("backgroundRestricted"),
                reportedAtMillis = permsJson.optLong("reportedAtMillis"),
            )
            else -> (deviceMap["permissions"] as? Map<*, *>)?.let(PlainDeviceFields::permissions)
        }

        // Battery stats.
        val statsJson = (deviceMap["statsE"] as? String)?.takeIf { deviceMap["statsEnc"] == true }
            ?.let { e2ee.openStringCached(childId, viewerUid, it, slot = "device/stats") }?.let { JSONObject(it) }
        val batteryStats = when {
            statsJson != null -> {
                val h = statsJson.optJSONArray("h")
                val th = statsJson.optJSONArray("th")
                BatteryStats(
                    lastChargeStartMillis = statsJson.optLong("s"),
                    lastChargeEndMillis = statsJson.optLong("e"),
                    lastChargeFromPercent = statsJson.optInt("f"),
                    lastChargeToPercent = statsJson.optInt("tp"),
                    hourly = if (h == null) emptyList() else (0 until h.length()).map {
                        val o = h.getJSONObject(it)
                        BatterySample(o.optLong("t"), o.optInt("p"), o.optInt("c"))
                    },
                    temperatureHistory = if (th == null) emptyList() else (0 until th.length()).map {
                        val o = th.getJSONObject(it)
                        BatterySample(o.optLong("t"), 0, o.optInt("c"))
                    },
                )
            }
            else -> (deviceMap["batteryStats"] as? Map<*, *>)?.let(PlainDeviceFields::batteryStats)
        }

        return DeviceInfo(
            online = online,
            batteryPercent = batteryPercent,
            model = model,
            lastSeenMillis = lastSeen,
            charging = charging,
            batteryDrainPerHour = drain,
            temperatureTenthsC = temp,
            // Shield reports these protection flags only in the plaintext guard map
            // (the encrypted permissions leave them out), so take them from there.
            permissions = permissions?.let { p ->
                val g = deviceMap["guard"] as? Map<*, *> ?: return@let p
                PlainDeviceFields.withGuardFlags(p, g)
            },
            batteryStats = batteryStats,
            guard = (deviceMap["guard"] as? Map<*, *>)?.also { g ->
                e2ee.noteChildReadsSlots(childId, g["aad2"] == true)
            }?.let(PlainDeviceFields::guard) ?: DeviceGuard(),
        )
    }
}

/** The plaintext forms of the device fields (pre-encryption writes, and the guard map). */
internal object PlainDeviceFields {

    fun permissions(p: Map<*, *>): DevicePermissions = DevicePermissions(
        location = p["location"] as? Boolean ?: false,
        locationAlways = p["locationAlways"] as? Boolean ?: false,
        accessibility = p["accessibility"] as? Boolean ?: false,
        usageAccess = p["usageAccess"] as? Boolean ?: false,
        notifications = p["notifications"] as? Boolean ?: false,
        batteryUnrestricted = p["batteryUnrestricted"] as? Boolean ?: false,
        fullScreenAlarm = p["fullScreenAlarm"] as? Boolean ?: false,
        storageAccess = p["storageAccess"] as? Boolean ?: false,
        powerSaveMode = p["powerSaveMode"] as? Boolean ?: false,
        locationServicesOff = p["locationServicesOff"] as? Boolean ?: false,
        backgroundRestricted = p["backgroundRestricted"] as? Boolean ?: false,
        reportedAtMillis = (p["reportedAtMillis"] as? Long) ?: 0L,
    )

    fun batteryStats(b: Map<*, *>): BatteryStats {
        @Suppress("UNCHECKED_CAST")
        val raw = b["hourly"] as? List<Map<String, Any?>> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val rawTemp = b["tempHistory"] as? List<Map<String, Any?>> ?: emptyList()
        return BatteryStats(
            lastChargeStartMillis = (b["lastChargeStartMillis"] as? Long) ?: 0L,
            lastChargeEndMillis = (b["lastChargeEndMillis"] as? Long) ?: 0L,
            lastChargeFromPercent = (b["lastChargeFromPercent"] as? Long)?.toInt() ?: 0,
            lastChargeToPercent = (b["lastChargeToPercent"] as? Long)?.toInt() ?: 0,
            hourly = raw.map {
                BatterySample(
                    atMillis = (it["t"] as? Long) ?: 0L,
                    percent = (it["p"] as? Long)?.toInt() ?: 0,
                    tempTenthsC = (it["c"] as? Long)?.toInt() ?: 0,
                )
            },
            temperatureHistory = rawTemp.map {
                BatterySample(
                    atMillis = (it["t"] as? Long) ?: 0L,
                    tempTenthsC = (it["c"] as? Long)?.toInt() ?: 0,
                )
            },
        )
    }

    /** The protection flags Shield reports only in the plaintext guard map [g]. */
    fun withGuardFlags(p: DevicePermissions, g: Map<*, *>): DevicePermissions = p.copy(
        adminActive = g["admin"] as? Boolean ?: p.adminActive,
        clockOk = g["clockOk"] as? Boolean ?: p.clockOk,
        gpsGenuine = g["gpsGenuine"] as? Boolean ?: p.gpsGenuine,
        parentKeysOk = g["parentKeysOk"] as? Boolean ?: p.parentKeysOk,
        adbOff = g["adbOff"] as? Boolean ?: p.adbOff,
    )

    /** The guard map; a flag that's missing counts as on. */
    fun guard(g: Map<*, *>): DeviceGuard = DeviceGuard(
        accessibility = g["accessibility"] as? Boolean ?: true,
        usageAccess = g["usageAccess"] as? Boolean ?: true,
        admin = g["admin"] as? Boolean ?: true,
        clockOk = g["clockOk"] as? Boolean ?: true,
        gpsGenuine = g["gpsGenuine"] as? Boolean ?: true,
        phoneZone = g["tz"] as? String ?: "",
        homeZone = g["homeTz"] as? String ?: "",
    )
}
