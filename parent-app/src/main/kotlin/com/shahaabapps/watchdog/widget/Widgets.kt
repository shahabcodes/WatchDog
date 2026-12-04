package com.shahaabapps.watchdog.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.compose.ui.unit.DpSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColor
import com.shahaabapps.core.common.Diag
import com.shahaabapps.watchdog.MainActivity
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import kotlinx.coroutines.withTimeoutOrNull

// ---------------------------------------------------------------- shared look

private val Ink = ColorProvider(day = Color(0xFF0B1630), night = Color(0xFFFFFFFF))
private val Muted = ColorProvider(day = Color(0xFF6B7488), night = Color(0xFF9AA4BD))
private val Accent = ColorProvider(day = Color(0xFF00133F), night = Color(0xFFF5B83D))
private val OnPrimary = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF00133F))
private val White = FixedColor(Color.White)
private val WhiteSoft = FixedColor(Color(0xD9FFFFFF))
private val Gold = FixedColor(Color(0xFFB7791F))
private val Red = FixedColor(Color(0xFFD64045))
private val Navy = FixedColor(Color(0xFF00133F))

private fun ago(millis: Long): String {
    if (millis <= 0L) return "a while ago"
    val m = ((System.currentTimeMillis() - millis) / 60_000L).coerceAtLeast(0)
    return when {
        m < 1 -> "just now"
        m < 60 -> "${m}m ago"
        m < 24 * 60 -> "${m / 60}h ago"
        else -> "${m / (24 * 60)}d ago"
    }
}

/**
 * A clock time ("2:41 PM", "Mon 2:41 PM", "Mar 3"). A widget is only redrawn on
 * a refresh, so "just now" would stay on screen long after it stopped being true.
 */
private fun clock(millis: Long): String {
    if (millis <= 0L) return ""
    val at = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    val today = java.time.LocalDate.now()
    val time = at.format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
    return when {
        at.toLocalDate() == today -> time
        at.toLocalDate().isAfter(today.minusDays(6)) ->
            at.format(java.time.format.DateTimeFormatter.ofPattern("EEE")) + " " + time
        else -> at.format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))
    }
}

/** Opens Watch Dog at a child's map, request or app rule (MainActivity's deep links). */
private fun openApp(context: Context, childId: String?, action: String?, requestId: String? = null, appPackage: String? = null): Intent =
    Intent(context, MainActivity::class.java)
        .setAction("widget:$action:$childId:${requestId.orEmpty()}:${appPackage.orEmpty()}")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .apply {
            if (childId != null && action != null) {
                putExtra(WatchdogMessagingService.EXTRA_CHILD_ID, childId)
                putExtra(WatchdogMessagingService.EXTRA_ACTION, action)
                requestId?.let { putExtra(WatchdogMessagingService.EXTRA_REQUEST_ID, it) }
                appPackage?.let { putExtra(WatchdogMessagingService.EXTRA_APP_PACKAGE, it) }
            }
        }

private fun decodeIcon(base64: String?): Bitmap? = base64?.let {
    runCatching {
        val bytes = Base64.decode(it, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

// Sizes each widget lays itself out for; the launcher picks the closest that fits.
private val SIZE_SMALL = DpSize(110.dp, 110.dp)
private val SIZE_WIDE = DpSize(250.dp, 110.dp)
private val SIZE_TALL = DpSize(110.dp, 180.dp)
private val SIZE_LARGE = DpSize(250.dp, 180.dp)
private val RESPONSIVE = SizeMode.Responsive(setOf(SIZE_SMALL, SIZE_WIDE, SIZE_TALL, SIZE_LARGE))

/** Narrow (about 2 cells wide). */
@Composable
private fun narrow(): Boolean = LocalSize.current.width < 200.dp

/** Short (about 2 cells high). */
@Composable
private fun short(): Boolean = LocalSize.current.height < 170.dp

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ImageProvider(R.drawable.widget_card))
            .padding(if (narrow()) 12.dp else 14.dp),
    ) { content() }
}

@Composable
private fun Header(title: String, subtitle: String?, badge: Int? = null, refresh: Boolean = true) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = TextStyle(color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                if (badge != null && badge > 0) {
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        "$badge",
                        modifier = GlanceModifier.background(ImageProvider(R.drawable.widget_count)).padding(horizontal = 8.dp, vertical = 2.dp),
                        style = TextStyle(color = Navy, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
            if (subtitle != null) Text(subtitle, style = TextStyle(color = Muted, fontSize = 12.sp), maxLines = 1)
        }
        if (refresh) {
            IconButton(R.drawable.ic_widget_refresh, "Refresh", actionRunCallback<RefreshAction>(), Accent, R.drawable.widget_btn_secondary)
        }
    }
}

/**
 * A round icon button: a [visualDp] circle inside a 48dp touch area, read out
 * by TalkBack as [description].
 */
@Composable
private fun IconButton(
    icon: Int,
    description: String,
    action: androidx.glance.action.Action,
    tint: androidx.glance.unit.ColorProvider,
    background: Int,
    visualDp: Int = 32,
) {
    Box(
        modifier = GlanceModifier
            .size(48.dp)
            .clickable(action)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = GlanceModifier.size(visualDp.dp).background(ImageProvider(background)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(tint),
                modifier = GlanceModifier.size((visualDp * 0.6f).dp),
            )
        }
    }
}

@Composable
private fun Empty(icon: Int, title: String, body: String?, onClick: Intent? = null) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(8.dp)
            .let { m -> if (onClick != null) m.clickable(actionStartActivity(onClick)) else m },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Accent),
            modifier = GlanceModifier.size(30.dp),
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(title, style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), maxLines = 2)
        if (body != null && !short()) Text(body, style = TextStyle(color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center), maxLines = 2)
    }
}

/** The 2 x 2 look: one big number, a label and a line under it. */
@Composable
private fun BigNumber(number: Int, label: String, line: String?, onClick: Intent) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(4.dp).clickable(actionStartActivity(onClick)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$number", style = TextStyle(color = Accent, fontSize = 34.sp, fontWeight = FontWeight.Bold))
        Text(label, style = TextStyle(color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        if (line != null) {
            Spacer(GlanceModifier.height(4.dp))
            Text(line, style = TextStyle(color = Muted, fontSize = 11.sp), maxLines = 2)
        }
    }
}

/**
 * The child's avatar: their initial on the same two-colour gradient as in the
 * app (seeded with the kid key, so it matches every screen and survives a rename).
 * [ring] marks the child the map shows; [dim] the others.
 */
@Composable
private fun Avatar(name: String, kidKey: String, sizeDp: Int, ring: Boolean = false, dim: Boolean = false) {
    val density = LocalContext.current.resources.displayMetrics.density.coerceAtMost(2f)
    val px = (sizeDp * density).toInt().coerceAtLeast(16)
    Image(
        provider = ImageProvider(avatarBitmap(name, kidKey, px, ring, dim)),
        contentDescription = null,
        modifier = GlanceModifier.size(sizeDp.dp),
    )
}

private fun avatarBitmap(name: String, kidKey: String, px: Int, ring: Boolean, dim: Boolean): Bitmap {
    val colors = com.shahaabapps.core.ui.theme.Brand.avatarColors(kidKey).map { it.toArgb() }
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val r = px / 2f
    val inset = if (ring) px * 0.08f else 0f
    paint.shader = android.graphics.LinearGradient(
        0f, 0f, px.toFloat(), px.toFloat(), colors.first(), colors.last(), android.graphics.Shader.TileMode.CLAMP,
    )
    if (dim) paint.alpha = 140
    canvas.drawCircle(r, r, r - inset, paint)
    paint.shader = null
    if (ring) {
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = px * 0.06f
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(r, r, r - paint.strokeWidth / 2f, paint)
        paint.style = android.graphics.Paint.Style.FILL
    }
    paint.color = android.graphics.Color.WHITE
    if (dim) paint.alpha = 170
    paint.textSize = (px - 2 * inset) * 0.44f
    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
    paint.textAlign = android.graphics.Paint.Align.CENTER
    val initial = name.trim().take(1).uppercase().ifBlank { "?" }
    canvas.drawText(initial, r, r - (paint.descent() + paint.ascent()) / 2f, paint)
    return bitmap
}

@Composable
private fun SignedOut() {
    val context = LocalContext.current
    Empty(R.drawable.ic_widget_lock, "Open Watch Dog", "Sign in to see your family here", openApp(context, null, null))
}

// ---------------------------------------------------------------- map widget

/** A child's live spot on a street map, with when it was seen and their battery. */
class ChildMapWidget : GlanceAppWidget() {
    override val sizeMode = RESPONSIVE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Read inside the content: an open widget session recomposes on each
        // update instead of calling provideGlance again.
        provideContent {
            // Read the change counter so any save redraws this widget.
            @Suppress("UNUSED_VARIABLE") val version = WidgetStore.changes.collectAsState().value
            val snapshot = WidgetStore.load(context)
            val chosen = WidgetStore.mapChildId(context)
            val child = snapshot.children.firstOrNull { it.id == chosen } ?: snapshot.children.firstOrNull()
            val map = child?.let { WidgetStore.loadMap(context, it.id) }
            MapContent(snapshot, child, map)
        }
    }
}

@Composable
private fun MapContent(snapshot: WidgetSnapshot, child: WidgetChild?, map: Bitmap?) {
    val context = LocalContext.current
    val narrow = narrow()
    val large = !narrow && !short()
    val openMap = actionStartActivity(openApp(context, child?.id, if (child != null) WatchdogMessagingService.ACTION_OPEN_MAP else null))
    val kids = snapshot.children
    // Two or three children fit as avatars across the top (tap one to show it);
    // more, or a small widget, step through them with the arrow.
    val pickers = !narrow && kids.size in 2..3
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ImageProvider(R.drawable.widget_map_bg))
            .clickable(openMap),
    ) {
        if (map != null) {
            Image(
                provider = ImageProvider(map),
                contentDescription = child?.let { "Map of where ${it.name} was last seen" } ?: "Map",
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(if (narrow) 2.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    pickers -> kids.forEach { k ->
                        Box(
                            modifier = GlanceModifier
                                .size(48.dp)
                                .clickable(actionRunCallback<SelectChildAction>(actionParametersOf(SelectChildAction.CHILD to k.id)))
                                .semantics { contentDescription = if (k.id == child?.id) "${k.name}, shown" else "Show ${k.name}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Avatar(k.name, k.kidKey, 32, ring = k.id == child?.id, dim = k.id != child?.id)
                        }
                    }
                    narrow -> {
                        Spacer(GlanceModifier.width(6.dp))
                        if (child != null && child.batteryPercent > 0) Battery(child)
                    }
                    else -> {
                        Spacer(GlanceModifier.width(8.dp))
                        Text(
                            "WATCH DOG",
                            modifier = GlanceModifier.background(ImageProvider(R.drawable.widget_glass_pill)).padding(horizontal = 10.dp, vertical = 5.dp),
                            style = TextStyle(color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                if (!narrow) {
                    IconButton(R.drawable.ic_widget_refresh, "Refresh", actionRunCallback<RefreshAction>(), White, R.drawable.widget_glass_circle, 34)
                }
                if (kids.size > 1 && !pickers) {
                    IconButton(
                        R.drawable.ic_widget_chevron_right, "Show next child", actionRunCallback<NextChildAction>(),
                        White, R.drawable.widget_glass_circle, if (narrow) 28 else 34,
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(R.drawable.widget_scrim))
                    .padding(
                        start = if (narrow) 10.dp else 16.dp,
                        end = if (narrow) 10.dp else 16.dp,
                        top = if (narrow) 18.dp else 28.dp,
                        bottom = if (narrow) 10.dp else 14.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    !snapshot.signedIn -> Text("Open Watch Dog to sign in", style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                    child == null -> Text("No children linked yet", style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                    else -> {
                        Avatar(child.name, child.kidKey, if (narrow) 26 else if (large) 44 else 38)
                        Spacer(GlanceModifier.width(if (narrow) 8.dp else 10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                child.name,
                                style = TextStyle(color = White, fontSize = if (narrow) 14.sp else if (large) 19.sp else 17.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                            // When the location was taken (not when the widget last
                            // refreshed), as a clock time that stays true between redraws.
                            Text(
                                when {
                                    child.latitude == null -> if (narrow) "No location yet" else "Waiting for a location"
                                    narrow -> clock(child.locationAtMillis)
                                    else -> "Seen ${clock(child.locationAtMillis)}"
                                },
                                style = TextStyle(color = WhiteSoft, fontSize = if (narrow) 11.sp else 12.sp),
                                maxLines = 1,
                            )
                        }
                        if (!narrow && child.batteryPercent > 0) Battery(child)
                        if (!narrow) {
                            IconButton(R.drawable.ic_widget_chevron_right, "Open map", openMap, White, R.drawable.widget_glass_circle, 30)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Battery(child: WidgetChild) {
    val low = child.batteryPercent <= 15 && !child.charging
    val color = if (low) FixedColor(Color(0xFFFF8A8A)) else White
    Row(
        modifier = GlanceModifier
            .background(ImageProvider(R.drawable.widget_glass_pill))
            .padding(start = 6.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
            .semantics {
                contentDescription = "Battery ${child.batteryPercent}%" + if (child.charging) ", charging" else ""
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(if (child.charging) R.drawable.ic_widget_bolt else R.drawable.ic_widget_battery),
            contentDescription = null,
            colorFilter = ColorFilter.tint(color),
            modifier = GlanceModifier.size(13.dp),
        )
        Spacer(GlanceModifier.width(3.dp))
        Text(
            "${child.batteryPercent}%",
            style = TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold),
        )
    }
}

// ---------------------------------------------------------------- recent apps widget

/** Apps installed on the children's phones in the last two weeks, newest first. */
class RecentAppsWidget : GlanceAppWidget() {
    override val sizeMode = RESPONSIVE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            @Suppress("UNUSED_VARIABLE") val version = WidgetStore.changes.collectAsState().value
            val snapshot = WidgetStore.load(context)
            val icons = snapshot.apps.associate { it.childId + "/" + it.packageName to decodeIcon(it.icon) }
            AppsContent(snapshot, icons)
        }
    }
}

@Composable
private fun AppsContent(snapshot: WidgetSnapshot, icons: Map<String, Bitmap?>) {
    val context = LocalContext.current
    val narrow = narrow()
    val short = short()
    val toReview = snapshot.apps.count { it.pending }
    fun rules(app: WidgetApp?) = openApp(
        context,
        app?.childId ?: snapshot.children.firstOrNull()?.id,
        WatchdogMessagingService.ACTION_APP_RULES,
        appPackage = app?.packageName,
    )
    Card {
        when {
            !snapshot.signedIn -> SignedOut()
            // 2 x 2: how many, and the newest.
            narrow && short -> {
                val first = snapshot.apps.firstOrNull()
                if (first == null) {
                    Empty(R.drawable.ic_widget_apps, "No new apps", null)
                } else {
                    BigNumber(
                        if (toReview > 0) toReview else snapshot.apps.size,
                        if (toReview > 0) "to review" else "new apps",
                        "${first.label} · ${first.childName}",
                        rules(first),
                    )
                }
            }
            snapshot.apps.isEmpty() -> {
                // One message, not the same thing in the header and the body.
                Header("New apps", null)
                Empty(R.drawable.ic_widget_apps, "Nothing new", "No apps installed in the last 14 days")
            }
            // 4 x 2: a row of tiles.
            short -> {
                Header("New apps", null, badge = toReview)
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    snapshot.apps.take(4).forEachIndexed { i, app ->
                        if (i > 0) Spacer(GlanceModifier.width(6.dp))
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(ImageProvider(R.drawable.widget_row))
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .clickable(actionStartActivity(rules(app))),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppIcon(app, icons, 34)
                            Spacer(GlanceModifier.height(4.dp))
                            Text(
                                app.label,
                                style = TextStyle(color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                maxLines = 1,
                            )
                            Text(
                                when {
                                    app.blocked -> "Blocked"
                                    app.pending -> "Review"
                                    else -> ago(app.installedAtMillis)
                                },
                                style = TextStyle(
                                    color = when {
                                        app.blocked -> Red
                                        app.pending -> Gold
                                        else -> Muted
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            // Tall: a list (narrow ones leave out the chips).
            else -> {
                Header(
                    "New apps",
                    if (narrow) null else if (toReview > 0) "$toReview waiting for your review" else "Installed in the last 14 days",
                    badge = toReview,
                    refresh = !narrow,
                )
                LazyColumn {
                    items(snapshot.apps, itemId = { (it.childId + it.packageName).hashCode().toLong() }) { app ->
                        Column {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(ImageProvider(R.drawable.widget_row))
                                    .padding(if (narrow) 8.dp else 10.dp)
                                    .clickable(actionStartActivity(rules(app))),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(app, icons, if (narrow) 32 else 38)
                                Spacer(GlanceModifier.width(if (narrow) 8.dp else 10.dp))
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    Text(app.label, style = TextStyle(color = Ink, fontSize = if (narrow) 13.sp else 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                                    Text(
                                        when {
                                            narrow && app.blocked -> "Blocked"
                                            narrow && app.pending -> "To review"
                                            narrow -> app.childName
                                            else -> "${app.childName} · ${ago(app.installedAtMillis)}"
                                        },
                                        style = TextStyle(
                                            color = when {
                                                narrow && app.blocked -> Red
                                                narrow && app.pending -> Gold
                                                else -> Muted
                                            },
                                            fontSize = 12.sp,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                if (!narrow) {
                                    when {
                                        app.blocked -> Chip("Blocked", R.drawable.widget_chip_blocked, Red)
                                        app.pending -> Chip("Review", R.drawable.widget_chip_review, Gold)
                                    }
                                }
                            }
                            Spacer(GlanceModifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app: WidgetApp, icons: Map<String, Bitmap?>, sizeDp: Int) {
    val icon = icons[app.childId + "/" + app.packageName]
    Box(
        modifier = GlanceModifier.size(sizeDp.dp).background(ImageProvider(R.drawable.widget_icon_bg)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size((sizeDp * 0.78f).dp))
        } else {
            Text(app.label.take(1).uppercase(), style = TextStyle(color = Accent, fontSize = (sizeDp * 0.42f).sp, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun Chip(text: String, background: Int, color: FixedColor) {
    Spacer(GlanceModifier.width(6.dp))
    Text(
        text,
        modifier = GlanceModifier.background(ImageProvider(background)).padding(horizontal = 9.dp, vertical = 4.dp),
        style = TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold),
    )
}

// ---------------------------------------------------------------- requests widget

/** The children's open asks, answered right from the home screen. */
class RequestsWidget : GlanceAppWidget() {
    override val sizeMode = RESPONSIVE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            @Suppress("UNUSED_VARIABLE") val version = WidgetStore.changes.collectAsState().value
            RequestsContent(WidgetStore.load(context))
        }
    }
}

@Composable
private fun RequestsContent(snapshot: WidgetSnapshot) {
    val context = LocalContext.current
    val narrow = narrow()
    val short = short()
    val n = snapshot.requests.size
    fun view(r: WidgetRequest) = openApp(context, r.childId, WatchdogMessagingService.ACTION_VIEW, requestId = r.requestId)
    Card {
        when {
            !snapshot.signedIn -> SignedOut()
            // 2 x 2: how many, and the newest ask (tap to answer in the app).
            narrow && short -> {
                val first = snapshot.requests.firstOrNull()
                if (first == null) {
                    Empty(R.drawable.ic_widget_check_circle, "All caught up", null)
                } else {
                    BigNumber(n, if (n == 1) "request" else "requests", "${first.childName} ${first.text}", view(first))
                }
            }
            // One message, not the same thing in the header and the body.
            n == 0 -> {
                Header("Requests", null)
                Empty(R.drawable.ic_widget_check_circle, "All caught up", "No asks right now")
            }
            // Short, or narrow: the newest ask whole, with its buttons; the rest
            // are counted (a second card would be cut off half-way).
            short || narrow -> {
                val first = snapshot.requests.first()
                Header("Requests", if (n > 1 && !narrow) "+${n - 1} more" else null, badge = n, refresh = !narrow)
                RequestCard(first, compactButtons = narrow, onOpen = view(first))
                if (narrow && n > 1) {
                    Text(
                        "+${n - 1} more",
                        modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp).clickable(actionStartActivity(view(first))),
                        style = TextStyle(color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
            else -> {
                Header("Requests", if (n == 1) "1 ask waiting" else "$n asks waiting", badge = n)
                LazyColumn {
                    items(snapshot.requests, itemId = { it.requestId.hashCode().toLong() }) { r ->
                        Column {
                            RequestCard(r, compactButtons = false, onOpen = view(r))
                            Spacer(GlanceModifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestCard(r: WidgetRequest, compactButtons: Boolean, onOpen: Intent) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ImageProvider(R.drawable.widget_row))
            .padding(if (compactButtons) 10.dp else 12.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(onOpen)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compactButtons) {
                Avatar(r.childName, r.kidKey, 32)
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(r.childName, style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(r.text, style = TextStyle(color = Ink, fontSize = 13.sp), maxLines = if (compactButtons) 3 else 2)
            }
            if (!compactButtons) Text(clock(r.createdAtMillis), style = TextStyle(color = Muted, fontSize = 11.sp))
        }
        Spacer(GlanceModifier.height(if (compactButtons) 6.dp else 8.dp))
        // Approve grants what one tap in the app would (see AskText); asks that
        // change a rule for good open the app's confirm instead.
        val approve = if (r.approveMinutes > 0) {
            actionRunCallback<RespondAction>(
                actionParametersOf(
                    RespondAction.CHILD to r.childId,
                    RespondAction.REQUEST to r.requestId,
                    RespondAction.APPROVED to true,
                    RespondAction.MINUTES to r.approveMinutes,
                ),
            )
        } else {
            actionStartActivity(openApp(context, r.childId, WatchdogMessagingService.ACTION_APPROVE, requestId = r.requestId))
        }
        val notNow = actionRunCallback<RespondAction>(
            actionParametersOf(
                RespondAction.CHILD to r.childId,
                RespondAction.REQUEST to r.requestId,
                RespondAction.APPROVED to false,
            ),
        )
        val approveLabel = if (r.approveMinutes > 0) {
            "Approve for ${com.shahaabapps.watchdog.messaging.AskText.duration(r.approveMinutes)}"
        } else "Approve"
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            ActionButton(if (compactButtons) null else "Approve", approveLabel, R.drawable.ic_widget_check, primary = true, approve)
            Spacer(GlanceModifier.width(8.dp))
            ActionButton(if (compactButtons) null else "Not now", "Not now", R.drawable.ic_widget_close, primary = false, notNow)
        }
    }
}

/** A 48dp-high answer button: its label, or (when narrow) just its icon. */
@Composable
private fun androidx.glance.layout.RowScope.ActionButton(
    label: String?,
    description: String,
    icon: Int,
    primary: Boolean,
    action: androidx.glance.action.Action,
) {
    val color = if (primary) OnPrimary else Accent
    Box(
        modifier = GlanceModifier
            .defaultWeight()
            .height(48.dp)
            .background(ImageProvider(if (primary) R.drawable.widget_btn_primary else R.drawable.widget_btn_secondary))
            .clickable(action)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (label == null) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(color),
                modifier = GlanceModifier.size(22.dp),
            )
        } else {
            Text(
                label,
                style = TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}

// ---------------------------------------------------------------- actions

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        // Redraw from what's saved at once (relative times move on), then fetch.
        Widgets.updateAll(context)
        WidgetRefreshWorker.refreshNow(context)
    }
}

/** Shows the next child on the map widgets. */
class NextChildAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val children = WidgetStore.load(context).children
        if (children.isEmpty()) return
        val current = children.indexOfFirst { it.id == WidgetStore.mapChildId(context) }.coerceAtLeast(0)
        WidgetStore.setMapChildId(context, children[(current + 1) % children.size].id)
        ChildMapWidget().updateAll(context)
    }
}

/** Shows the tapped child on the map widgets. */
class SelectChildAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val childId = parameters[CHILD] ?: return
        WidgetStore.setMapChildId(context, childId)
        ChildMapWidget().updateAll(context)
    }

    companion object {
        val CHILD = ActionParameters.Key<String>("childId")
    }
}

/** Approve / Not now on a request, straight from the widget. */
class RespondAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val childId = parameters[CHILD] ?: return
        val requestId = parameters[REQUEST] ?: return
        val approved = parameters[APPROVED] ?: return
        val minutes = parameters[MINUTES] ?: 0
        // Hide it at once (here and in the notification shade); a failed answer
        // comes back with the next refresh.
        WidgetStore.removeRequest(context, requestId)
        RequestsWidget().updateAll(context)
        com.shahaabapps.watchdog.messaging.RequestNotices.answered(context, requestId)
        val grantUntil = if (approved && minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        val result = withTimeoutOrNull(8_000L) {
            WidgetRefresher.deps(context).requests().respond(childId, requestId, approved, grantUntil)
        }
        Diag.action("widget.respond", "approved=$approved ok=${result is com.shahaabapps.core.common.AppResult.Success}")
        if (result !is com.shahaabapps.core.common.AppResult.Success) WidgetRefreshWorker.refreshNow(context)
    }

    companion object {
        val CHILD = ActionParameters.Key<String>("childId")
        val REQUEST = ActionParameters.Key<String>("requestId")
        val APPROVED = ActionParameters.Key<Boolean>("approved")
        val MINUTES = ActionParameters.Key<Int>("minutes")
    }
}

// ---------------------------------------------------------------- receivers

abstract class WatchDogWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshWorker.schedule(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetRefreshWorker.schedule(context)
        WidgetRefreshWorker.refreshNow(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!Widgets.anyPlaced(context)) WidgetRefreshWorker.cancel(context)
    }
}

class ChildMapWidgetReceiver : WatchDogWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChildMapWidget()
}

class RecentAppsWidgetReceiver : WatchDogWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentAppsWidget()
}

class RequestsWidgetReceiver : WatchDogWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RequestsWidget()
}

object Widgets {
    private val receivers = listOf(
        ChildMapWidgetReceiver::class.java,
        RecentAppsWidgetReceiver::class.java,
        RequestsWidgetReceiver::class.java,
    )

    fun anyPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return receivers.any { runCatching { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }.getOrDefault(false) }
    }

    suspend fun updateAll(context: Context) {
        runCatching { ChildMapWidget().updateAll(context) }
        runCatching { RecentAppsWidget().updateAll(context) }
        runCatching { RequestsWidget().updateAll(context) }
    }
}
