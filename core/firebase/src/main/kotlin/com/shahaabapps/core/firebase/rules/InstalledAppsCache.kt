package com.shahaabapps.core.firebase.rules

import android.content.Context
import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.model.InstalledApp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The child's app list as this phone last read it, so the Apps tab shows it at once
 * after Watch Dog was swiped away, instead of waiting for Firebase, the child's key
 * and a fresh decrypt of every icon.
 *
 * The list is end-to-end encrypted in Firebase; here it's sealed with this phone's
 * own key ([DeviceKeyStore.sealFast], a data key wrapped by a non-exportable
 * Keystore key), in app-private storage, one file per signed-in parent and child.
 * Cleared on sign-out.
 */
object InstalledAppsCache {
    private const val DIR = "apps-cache"

    private fun dir(context: Context) = File(context.applicationContext.filesDir, DIR)

    private fun file(context: Context, viewerUid: String, childId: String): File =
        File(dir(context), "${safe(viewerUid)}_${safe(childId)}.bin")

    private fun safe(id: String) = id.filter { it.isLetterOrDigit() }

    fun read(context: Context, viewerUid: String?, childId: String): List<InstalledApp>? = runCatching {
        if (viewerUid == null) return null
        val f = file(context, viewerUid, childId)
        if (!f.exists()) return null
        decode(String(DeviceKeyStore(context.applicationContext).openFast(f.readBytes()), Charsets.UTF_8))
    }.getOrNull()

    fun write(context: Context, viewerUid: String?, childId: String, apps: List<InstalledApp>) {
        if (viewerUid == null) return
        runCatching {
            val sealed = DeviceKeyStore(context.applicationContext).sealFast(encode(apps).toByteArray(Charsets.UTF_8))
            val target = file(context, viewerUid, childId)
            target.parentFile?.mkdirs()
            // Whole-file replace, so a crash mid-write never leaves half a list.
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeBytes(sealed)
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
        }
    }

    /** Forget every saved list (on sign-out, so the next account starts clean). */
    fun clear(context: Context) {
        runCatching { dir(context).deleteRecursively() }
    }

    /** The same compact form the child's phone uploads. */
    fun encode(apps: List<InstalledApp>): String = JSONArray().apply {
        apps.forEach {
            put(
                JSONObject()
                    .put("p", it.packageName)
                    .put("l", it.label)
                    .put("i", it.icon ?: "")
                    .put("t", it.installedAtMillis)
                    .put("sys", it.preinstalled),
            )
        }
    }.toString()

    fun decode(json: String): List<InstalledApp> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            InstalledApp(
                packageName = o.optString("p"),
                label = o.optString("l"),
                icon = o.optString("i").ifBlank { null },
                installedAtMillis = o.optLong("t"),
                preinstalled = o.optBoolean("sys", false),
            )
        }
    }
}
