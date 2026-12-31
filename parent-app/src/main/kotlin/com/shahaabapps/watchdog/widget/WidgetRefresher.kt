package com.shahaabapps.watchdog.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.childphoto.ChildPhotoRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceNameOf
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.util.DAY_MS
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.snapshotHalfSpanDegrees
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.snapshotter.MapSnapshotter
import kotlin.coroutines.resume

/** An answer about a child's picture: [jpeg] is null when they have none. */
private class PhotoAnswer(val jpeg: ByteArray?)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun auth(): AuthRepository
    fun children(): ChildRepository
    fun device(): DeviceRepository
    fun rules(): AppRulesRepository
    fun pending(): PendingAppsRepository
    fun protection(): ProtectionRepository
    fun requests(): RequestRepository
    fun photos(): ChildPhotoRepository
}

/**
 * Reads the latest location, recent installs and open requests of every linked
 * child (decrypted on this phone), renders a small map per child, saves it all for
 * the widgets and redraws them.
 */
object WidgetRefresher {
    private const val READ_TIMEOUT_MS = 12_000L
    /** How long to wait for the server after the first (often cached) answer. */
    private const val SETTLE_MS = 1_500L
    private const val RECENT_APPS_DAYS = 14
    private const val MAX_APPS = 12
    private const val MAP_W = 360
    private const val MAP_H = 200
    private const val PIXEL_RATIO = 1.5f
    private const val MAP_ZOOM = 15.0
    private const val RENDER_TIMEOUT_MS = 20_000L

    /** Extra map height rendered, then cropped off with the baked-in attribution. */
    private const val ATTRIBUTION_CROP_DP = 22

    /** Web-Mercator maps stop at about this latitude, north and south. */
    private const val MAX_MERCATOR_LAT = 85.0

    // The child's pin on the map: a soft halo and a shadow under their avatar (initial on their colours, white ring).
    private const val DOT_HALO_COLOR = 0x334285F4
    private const val DOT_SHADOW_COLOR = 0x55000000
    private const val DOT_HALO_RADIUS = 56f
    private const val DOT_SHADOW_DROP = 2f
    private const val DOT_SHADOW_RADIUS = 22f
    private const val DOT_RING_RADIUS = 21f
    /** The avatar pin is a little bigger than the old dot, so its initial reads. */
    private const val PIN_EXTRA_RADIUS = 9f

    fun deps(context: Context): WidgetEntryPoint =
        EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

    suspend fun refresh(context: Context) {
        val app = context.applicationContext
        val d = deps(app)
        val uid = d.auth().currentUserIdOrNull()
        if (uid == null) {
            WidgetStore.clear(app)
            BellLog.clear(app)
            WidgetStore.save(app, WidgetSnapshot(signedIn = false))
            Widgets.updateAll(app)
            return
        }
        val started = System.currentTimeMillis()
        val old = WidgetStore.load(app)
        // No answer (no network in the background, sign-in not ready): keep what the
        // widgets show. An empty list here once read as "No children linked yet".
        val linked = d.children().observeLinkedChildren(uid).firstOrNull()
        if (linked == null) {
            Diag.warn("widget", "refresh: no answer about the children in ${READ_TIMEOUT_MS}ms; kept the last widgets")
            return
        }
        val now = System.currentTimeMillis()
        val children = ArrayList<WidgetChild>()
        val apps = ArrayList<WidgetApp>()
        val requests = ArrayList<WidgetRequest>()
        for (child in linked) {
            val id = child.childId
            val name = child.profile.name.ifBlank { str(R.string.p_child) }
            val location = d.device().observeLocation(id)
                .firstOrNull()
                ?.takeIf { it.timestampMillis > 0 }
            val previous = old.children.firstOrNull { it.id == id }
            children += widgetChild(child, name, location, previous)
            // Their profile picture; with no answer the one the widgets have stays.
            val photo = d.photos().observe(id).map { PhotoAnswer(it) }.firstOrNull()
            val photoChanged = photo != null && WidgetStore.savePhoto(app, child.kidKey, photo.jpeg)
            if (location != null && (photoChanged || mapIsStale(app, id, location, previous, name))) {
                renderMap(app, location.latitude, location.longitude, name, child.kidKey)?.let { WidgetStore.saveMap(app, id, it) }
            }
            apps += recentApps(d, id, name, now) ?: old.apps.filter { it.childId == id }
            requests += pendingRequests(d, child, name) ?: old.requests.filter { it.childId == id }
        }
        WidgetFaces.redrawDone(app)
        WidgetStore.save(
            app,
            WidgetSnapshot(
                signedIn = true,
                children = children,
                apps = apps.sortedByDescending { it.installedAtMillis }.take(MAX_APPS),
                requests = requests.sortedByDescending { it.createdAtMillis },
                updatedAtMillis = now,
            ),
        )
        Widgets.updateAll(app)
        Diag.info(
            "widget",
            "refresh children=${children.size} located=${children.count { it.latitude != null }} " +
                "apps=${apps.size} asks=${requests.size} in ${System.currentTimeMillis() - started}ms",
        )
    }

    /** The map card's row for [child]: its newest fix ([location], null without one), else the last one shown. */
    private fun widgetChild(child: ChildAccount, name: String, location: ChildLocation?, previous: WidgetChild?): WidgetChild {
        // A child with several phones: the map card says which one it shows.
        val phoneCount = child.kid?.phones?.size ?: 1
        val model = deviceNameOf(child.device.model)
        return WidgetChild(
            id = child.childId,
            name = if (phoneCount > 1 && model.isNotEmpty()) "$name · $model" else name,
            latitude = location?.latitude ?: previous?.latitude,
            longitude = location?.longitude ?: previous?.longitude,
            locationAtMillis = location?.timestampMillis ?: previous?.locationAtMillis ?: 0L,
            batteryPercent = child.device.batteryPercent,
            charging = child.device.charging,
            kidKey = child.kidKey,
        )
    }

    /** The saved map no longer shows [location]: the child moved, or there's no map yet. */
    private fun mapIsStale(app: Context, id: String, location: ChildLocation, previous: WidgetChild?, name: String): Boolean =
        previous == null ||
            // The pin shows the child's initial: redraw after a rename.
            previous.name.substringBefore(" · ") != name ||
            previous.latitude != location.latitude ||
            previous.longitude != location.longitude ||
            // The pin shows their character and colour: redraw after either changes.
            WidgetFaces.redrawPending(app) ||
            WidgetStore.loadMap(app, id) == null

    /** Apps [id] installed lately (or still waiting for review), for the Recent apps widget; null without an answer. */
    private suspend fun recentApps(d: WidgetEntryPoint, id: String, name: String, now: Long): List<WidgetApp>? {
        val installed = d.rules().observeInstalledApps(id).firstOrNull() ?: return null
        val rules = d.rules().observeAppRules(id).firstOrNull().orEmpty().associateBy { it.packageName }
        val pending = d.pending().observe(id).firstOrNull().orEmpty().map { it.packageName }.toSet()
        val protection = d.protection().observe(id).firstOrNull()
        val holdBlocked = protection != null && protection.blockNewApps && protection.newAppsBlocked
        val since = now - RECENT_APPS_DAYS * DAY_MS
        return installed.filter { (it.installedAtMillis >= since && !it.preinstalled) || it.packageName in pending }.map { a ->
            val rule = rules[a.packageName]
            val isPending = a.packageName in pending && rule == null
            WidgetApp(
                childId = id,
                childName = name,
                packageName = a.packageName,
                label = a.label.ifBlank { a.packageName },
                icon = a.icon,
                installedAtMillis = a.installedAtMillis,
                pending = isPending,
                blocked = rule?.blocked == true || (isPending && holdBlocked),
            )
        }
    }

    /** [child]'s asks still waiting for an answer, for the Requests widget; null without an answer. */
    private suspend fun pendingRequests(d: WidgetEntryPoint, child: ChildAccount, name: String): List<WidgetRequest>? =
        d.requests().observe(child.childId).firstOrNull()
            ?.filter { it.status == RequestStatus.PENDING }
            ?.map { r ->
                WidgetRequest(
                    child.childId, name, r.id, askText(r), r.createdAtMillis,
                    kidKey = child.kidKey,
                    approveMinutes = AskText.quickApproveMinutes(r.kind, r.minutes),
                )
            }

    /** "asks to unlock YouTube", "asks for 15 more minutes on YouTube". */
    private fun askText(r: TimeRequest): String =
        AskText.asks(r.kind, r.appLabel, r.minutes)

    /**
     * The latest value once it settles. The first answer in this background
     * refresh is usually the phone's cached copy (a new ask wasn't in it, so the
     * widget missed it); the server's answer follows within a moment.
     */
    private suspend fun <T> Flow<T>.firstOrNull(): T? = coroutineScope {
        var latest: T? = null
        val first = CompletableDeferred<Unit>()
        val job = launch {
            runCatching { collect { latest = it; first.complete(Unit) } }
            first.complete(Unit)
        }
        withTimeoutOrNull(READ_TIMEOUT_MS) { first.await() }
        if (latest != null) withTimeoutOrNull(SETTLE_MS) { job.join() }
        job.cancel()
        latest
    }

    /** A light or dark street map centred on the spot, with the child's avatar pin drawn on (as on the Map tab). */
    private suspend fun renderMap(context: Context, lat: Double, lng: Double, name: String, kidKey: String): Bitmap? =
        withTimeoutOrNull(RENDER_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                runCatching {
                    MapLibre.getInstance(context)
                    // Logical size at 2x pixels, so streets and labels stay crisp on
                    // the home screen; render a strip taller and crop the baked-in
                    // attribution off the bottom (it lives in the app's About screen).
                    val h = MAP_H + ATTRIBUTION_CROP_DP
                    val (dLat, dLng) = snapshotHalfSpanDegrees(lat, MAP_ZOOM, MAP_W, h)
                    val bounds = LatLngBounds.from(
                        (lat + dLat).coerceAtMost(MAX_MERCATOR_LAT),
                        lng + dLng,
                        (lat - dLat).coerceAtLeast(-MAX_MERCATOR_LAT),
                        lng - dLng,
                    )
                    val options = MapSnapshotter.Options(MAP_W, h)
                        .withPixelRatio(PIXEL_RATIO)
                        .withStyle(MapStyle.AUTO.resolvedStyleUrl())
                        .withRegion(bounds)
                        .withLogo(false)
                    val snapshotter = MapSnapshotter(context, options)
                    suspendCancellableCoroutine { cont ->
                        cont.invokeOnCancellation { runCatching { snapshotter.cancel() } }
                        snapshotter.start(
                            { snap ->
                                val full = snap.bitmap
                                val keep = (MAP_H * PIXEL_RATIO).toInt().coerceAtMost(full.height)
                                val out = Bitmap.createBitmap(full, 0, 0, full.width, keep)
                                    .copy(Bitmap.Config.ARGB_8888, true)
                                drawPin(context, out, name, kidKey)
                                if (cont.isActive) cont.resume(out)
                            },
                            { error ->
                                Diag.warn("widget", "map snapshot failed: $error")
                                if (cont.isActive) cont.resume(null)
                            },
                        )
                    }
                }.getOrNull()
            }
        }

    private fun drawPin(context: Context, bitmap: Bitmap, name: String, kidKey: String) {
        val c = Canvas(bitmap)
        val cx = bitmap.width / 2f
        val cy = bitmap.height / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = DOT_HALO_COLOR
        c.drawCircle(cx, cy, DOT_HALO_RADIUS, p)
        p.color = DOT_SHADOW_COLOR
        c.drawCircle(cx, cy + DOT_SHADOW_DROP, DOT_SHADOW_RADIUS + PIN_EXTRA_RADIUS, p)
        val size = ((DOT_RING_RADIUS + PIN_EXTRA_RADIUS) * 2).toInt()
        val pin = avatarBitmap(
            name, kidKey, size, ring = true, dim = false,
            photo = WidgetStore.loadPhoto(context, kidKey), face = WidgetFaces.of(context, kidKey),
        )
        c.drawBitmap(pin, cx - size / 2f, cy - size / 2f, null)
    }
}
