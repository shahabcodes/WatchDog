package com.shahaabapps.core.firebase.child

import com.google.firebase.firestore.DocumentSnapshot
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceGuard
import com.shahaabapps.core.model.DeviceInfo
import com.shahaabapps.core.model.DeviceKind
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
        // Heartbeat (model/battery/charging/drain/temp).
        val hb = openSealed(childId, viewerUid, deviceMap, "hb", "hbEnc", slot = "device/hb")
        val permissions = openSealed(childId, viewerUid, deviceMap, "permsE", "permsEnc", slot = "device/perms")
            ?.let(SealedDeviceFields::permissions)
            ?: (deviceMap["permissions"] as? Map<*, *>)?.let(PlainDeviceFields::permissions)
        val batteryStats = openSealed(childId, viewerUid, deviceMap, "statsE", "statsEnc", slot = "device/stats")
            ?.let(SealedDeviceFields::batteryStats)
            ?: (deviceMap["batteryStats"] as? Map<*, *>)?.let(PlainDeviceFields::batteryStats)
        val guardMap = deviceMap["guard"] as? Map<*, *>
        return heartbeat(hb, deviceMap).copy(
            // Shield reports these protection flags only in the plaintext guard map
            // (the encrypted permissions leave them out), so take them from there.
            permissions = permissions?.let { p -> guardMap?.let { PlainDeviceFields.withGuardFlags(p, it) } ?: p },
            batteryStats = batteryStats,
            guard = guardMap?.also { g -> e2ee.noteChildReadsSlots(childId, g["aad2"] == true) }
                ?.let(PlainDeviceFields::guard) ?: DeviceGuard(),
        )
    }

    /** The heartbeat fields, from the opened heartbeat [hb] when there is one, else the plaintext ones. */
    private fun heartbeat(hb: JSONObject?, deviceMap: Map<String, Any?>): DeviceInfo = DeviceInfo(
        online = deviceMap["online"] as? Boolean ?: false,
        batteryPercent = hb?.optInt("bp") ?: (deviceMap["batteryPercent"] as? Long)?.toInt() ?: 0,
        model = hb?.optString("m") ?: deviceMap["model"] as? String ?: "",
        lastSeenMillis = deviceMap["lastSeenMillis"] as? Long ?: 0L,
        charging = hb?.optBoolean("ch") ?: deviceMap["charging"] as? Boolean ?: false,
        batteryDrainPerHour = hb?.optDouble("dr") ?: (deviceMap["batteryDrainPerHour"] as? Number)?.toDouble() ?: 0.0,
        temperatureTenthsC = hb?.optInt("tc") ?: (deviceMap["temperatureTenthsC"] as? Long)?.toInt() ?: 0,
    )

    /** Opens the sealed device field [field] when [flag] marks it encrypted; null otherwise. */
    private fun openSealed(
        childId: String,
        viewerUid: String?,
        deviceMap: Map<String, Any?>,
        field: String,
        flag: String,
        slot: String,
    ): JSONObject? {
        val sealed = (deviceMap[field] as? String)?.takeIf { deviceMap[flag] == true } ?: return null
        return e2ee.openStringCached(childId, viewerUid, sealed, slot = slot)?.let { JSONObject(it) }
    }
}

/** The names of the two facts a device reports about itself, the same in the sealed and the plaintext form. */
internal object DeviceFactFields {
    const val STARTS_ON_BOOT = "startsOnBoot"
    const val DEVICE_KIND = "deviceKind"
}

/** The encrypted forms of the device fields, once opened. */
internal object SealedDeviceFields {

    fun permissions(json: JSONObject): DevicePermissions = DevicePermissions(
        location = json.optBoolean("location"),
        locationAlways = json.optBoolean("locationAlways"),
        accessibility = json.optBoolean("accessibility"),
        usageAccess = json.optBoolean("usageAccess"),
        notifications = json.optBoolean("notifications"),
        batteryUnrestricted = json.optBoolean("batteryUnrestricted"),
        fullScreenAlarm = json.optBoolean("fullScreenAlarm"),
        storageAccess = json.optBoolean("storageAccess"),
        powerSaveMode = json.optBoolean("powerSaveMode"),
        locationServicesOff = json.optBoolean("locationServicesOff"),
        backgroundRestricted = json.optBoolean("backgroundRestricted"),
        reportedAtMillis = json.optLong("reportedAtMillis"),
        // Missing (an older Okiddo Kids) or not of the expected type reads as unknown, never as "off".
        startsOnBoot = json.opt(DeviceFactFields.STARTS_ON_BOOT) as? Boolean,
        deviceKind = DeviceKind.ofWire(json.opt(DeviceFactFields.DEVICE_KIND) as? String),
    )

    fun batteryStats(json: JSONObject): BatteryStats {
        val h = json.optJSONArray("h")
        val th = json.optJSONArray("th")
        return BatteryStats(
            lastChargeStartMillis = json.optLong("s"),
            lastChargeEndMillis = json.optLong("e"),
            lastChargeFromPercent = json.optInt("f"),
            lastChargeToPercent = json.optInt("tp"),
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
        startsOnBoot = p[DeviceFactFields.STARTS_ON_BOOT] as? Boolean,
        deviceKind = DeviceKind.ofWire(p[DeviceFactFields.DEVICE_KIND] as? String),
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
