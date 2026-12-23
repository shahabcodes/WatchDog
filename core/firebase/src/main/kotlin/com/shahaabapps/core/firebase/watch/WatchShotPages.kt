package com.shahaabapps.core.firebase.watch

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.firebase.FirebaseEmulators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/**
 * Reads a child's watched-app screenshots straight from the server, past the
 * phone's local database.
 *
 * Through that database every shot (image inline) was also stored in it, and a
 * query it couldn't answer from memory made it read all of them first. That took
 * many seconds on a phone with a few days of shots, and nothing else got through
 * meanwhile: screens stayed empty, and the parent's own changes (a rule, a
 * screenshot request) sat unsent behind it with "Syncing…" up. This way nothing
 * is read from, or added to, that database: a light list of what is new (times
 * only), then each shot on its own.
 */
class WatchShotPages @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    /** The newest [limit] shots after [sinceMillis], without their images. */
    suspend fun listNewer(childId: String, sinceMillis: Long, limit: Int): WatchShotList = withContext(Dispatchers.IO) {
        runCatching {
            post("${documents()}/children/$childId:runQuery", listQuery(sinceMillis, limit))?.let(::stubs)
        }.fold(
            onSuccess = { it?.let(WatchShotList::Shots) ?: WatchShotList.Refused },
            onFailure = { if (it is IOException) WatchShotList.Offline else WatchShotList.Refused },
        )
    }

    /** One shot, sealed; null when it is gone or couldn't be read. */
    suspend fun fetch(childId: String, id: String): WatchShotRecord? = withContext(Dispatchers.IO) {
        runCatching {
            val doc = JSONObject(get("${documents()}/children/$childId/watchShots/$id") ?: return@runCatching null)
            val fields = doc.optJSONObject("fields") ?: return@runCatching null
            WatchShotRecord(
                id = id,
                capturedAtMillis = fields.long("capturedAtMillis") ?: return@runCatching null,
                sealedMeta = fields.string("e") ?: return@runCatching null,
                sealedImage = fields.string("data").orEmpty(),
            )
        }.getOrNull()
    }

    private fun stubs(body: String): List<WatchShotStub>? {
        val rows = JSONArray(body)
        val out = ArrayList<WatchShotStub>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (row.has("error")) return null
            row.optJSONObject("document")?.let(::stub)?.let(out::add)
        }
        return out
    }

    private fun documents(): String {
        val settings = firestore.firestoreSettings
        return documentsUrl(settings.host, settings.isSslEnabled, firestore.app.options.projectId.orEmpty())
    }

    private suspend fun post(url: String, body: String): String? = call(url) {
        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        outputStream.use { it.write(body.toByteArray()) }
    }

    private suspend fun get(url: String): String? = call(url) { requestMethod = "GET" }

    private suspend fun call(url: String, send: HttpURLConnection.() -> Unit): String? {
        val idToken = auth.currentUser?.getIdToken(false)?.await()?.token ?: return null
        val appCheck = appCheckToken()
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = CONNECT_MS
            connection.readTimeout = READ_MS
            connection.setRequestProperty("Authorization", "Bearer $idToken")
            appCheck?.let { connection.setRequestProperty("X-Firebase-AppCheck", it) }
            connection.send()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    // The emulators don't check App Check, and there is no provider there to ask.
    private suspend fun appCheckToken(): String? =
        if (FirebaseEmulators.enabled) {
            null
        } else {
            runCatching { FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token }.getOrNull()
        }

    private fun stub(doc: JSONObject): WatchShotStub? {
        val at = doc.optJSONObject("fields")?.long("capturedAtMillis") ?: return null
        return WatchShotStub(id = doc.optString("name").substringAfterLast('/'), capturedAtMillis = at)
    }

    private fun JSONObject.long(name: String): Long? = optJSONObject(name)?.optString("integerValue")?.toLongOrNull()

    private fun JSONObject.string(name: String): String? =
        optJSONObject(name)?.takeIf { it.has("stringValue") }?.getString("stringValue")

    companion object {
        private const val CONNECT_MS = 10_000
        private const val READ_MS = 30_000

        /** The server's address for the project's documents (pure, for tests). */
        fun documentsUrl(host: String, ssl: Boolean, project: String): String =
            "${if (ssl) "https" else "http"}://$host/v1/projects/$project/databases/(default)/documents"

        /** The question: shots after [sinceMillis], newest first, their times only (pure, for tests). */
        fun listQuery(sinceMillis: Long, limit: Int): String =
            """{"structuredQuery":{"select":{"fields":[{"fieldPath":"capturedAtMillis"}]},""" +
                """"from":[{"collectionId":"watchShots"}],""" +
                """"where":{"fieldFilter":{"field":{"fieldPath":"capturedAtMillis"},"op":"GREATER_THAN",""" +
                """"value":{"integerValue":"$sinceMillis"}}},""" +
                """"orderBy":[{"field":{"fieldPath":"capturedAtMillis"},"direction":"DESCENDING"}],"limit":$limit}}"""
    }
}
