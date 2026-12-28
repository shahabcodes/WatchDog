package com.shahaabapps.watchdog.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Brand
import com.shahaabapps.watchdog.MainActivity
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import android.graphics.Color as AndroidColor
import androidx.glance.unit.ColorProvider as FixedColor

// ---------------------------------------------------------------- shared look

internal val Ink = ColorProvider(day = Color(0xFF0B1630), night = Color(0xFFFFFFFF))
internal val Muted = ColorProvider(day = Color(0xFF6B7488), night = Color(0xFF9AA4BD))
internal val Accent = ColorProvider(day = Color(0xFF2563EB), night = Color(0xFF8AB4FF))
internal val OnPrimary = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFFFFFFFF))
internal val White = FixedColor(Color.White)
internal val WhiteSoft = FixedColor(Color(0xD9FFFFFF))
internal val Gold = FixedColor(Color(0xFFB7791F))
internal val Red = FixedColor(Color(0xFFD64045))
private val Navy = FixedColor(Color.White)

/** Opens Watch Dog at a child's map, request or app rule (MainActivity's deep links). */
internal fun openApp(context: Context, childId: String?, action: String?, requestId: String? = null, appPackage: String? = null): Intent =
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

internal fun decodeIcon(base64: String?): Bitmap? = base64?.let {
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
internal val RESPONSIVE = SizeMode.Responsive(setOf(SIZE_SMALL, SIZE_WIDE, SIZE_TALL, SIZE_LARGE))

/** Narrow (about 2 cells wide). */
@Composable
internal fun narrow(): Boolean = LocalSize.current.width < 200.dp

/** Short (about 2 cells high). */
@Composable
internal fun short(): Boolean = LocalSize.current.height < 170.dp

@Composable
internal fun Card(content: @Composable () -> Unit) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ImageProvider(R.drawable.widget_card))
            .padding(if (narrow()) 12.dp else 14.dp),
    ) { content() }
}

@Composable
internal fun Header(title: String, subtitle: String?, badge: Int? = null, refresh: Boolean = true) {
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
                        modifier = GlanceModifier.background(ImageProvider(R.drawable.widget_count)).padding(
                            horizontal = 8.dp,
                            vertical = 2.dp,
                        ),
                        style = TextStyle(color = Navy, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
            if (subtitle != null) Text(subtitle, style = TextStyle(color = Muted, fontSize = 12.sp), maxLines = 1)
        }
        if (refresh) {
            IconButton(R.drawable.ic_widget_refresh, str(
                R.string.p_refresh,
            ), actionRunCallback<RefreshAction>(), Accent, R.drawable.widget_btn_secondary)
        }
    }
}

/**
 * A round icon button: a [visualDp] circle inside a 48dp touch area, read out
 * by TalkBack as [description].
 */
@Composable
internal fun IconButton(
    icon: Int,
    description: String,
    action: Action,
    tint: FixedColor,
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
internal fun Empty(icon: Int, title: String, body: String?, onClick: Intent? = null) {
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
        Text(
            title,
            style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            maxLines = 2,
        )
        if (body != null && !short()) Text(
            body,
            style = TextStyle(color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center),
            maxLines = 2,
        )
    }
}

/** The 2 x 2 look: one big number, a label and a line under it. */
@Composable
internal fun BigNumber(number: Int, label: String, line: String?, onClick: Intent) {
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
internal fun Avatar(name: String, kidKey: String, sizeDp: Int, ring: Boolean = false, dim: Boolean = false) {
    val density = LocalContext.current.resources.displayMetrics.density.coerceAtMost(2f)
    val px = (sizeDp * density).toInt().coerceAtLeast(16)
    Image(
        provider = ImageProvider(
            avatarBitmap(
                name, kidKey, px, ring, dim,
                WidgetStore.loadPhoto(LocalContext.current, kidKey), WidgetFaces.of(LocalContext.current, kidKey),
            ),
        ),
        contentDescription = null,
        modifier = GlanceModifier.size(sizeDp.dp),
    )
}

// The avatar bitmap: ring inset and width, and the initial's size, as shares of its size;
// alphas (0..255) for a dimmed (not chosen) child.
private const val AVATAR_RING_INSET = 0.08f
private const val AVATAR_RING_WIDTH = 0.06f
private const val AVATAR_TEXT_SCALE = 0.44f
private const val DIM_DISC_ALPHA = 140
private const val DIM_TEXT_ALPHA = 170

@Suppress("LongParameterList")
internal fun avatarBitmap(
    name: String,
    kidKey: String,
    px: Int,
    ring: Boolean,
    dim: Boolean,
    photo: Bitmap? = null,
    face: WidgetFace? = null,
): Bitmap {
    val colors = face?.colors ?: Brand.avatarColors(kidKey).map { it.toArgb() }
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = px / 2f
    val inset = if (ring) px * AVATAR_RING_INSET else 0f
    paint.shader = LinearGradient(
        0f, 0f, px.toFloat(), px.toFloat(), colors.first(), colors.last(), Shader.TileMode.CLAMP,
    )
    if (photo != null) {
        // Their picture, cropped to the disc, in place of the colours and the initial.
        paint.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(px.toFloat() / photo.width, px.toFloat() / photo.height) })
        }
    }
    if (dim) paint.alpha = DIM_DISC_ALPHA
    canvas.drawCircle(r, r, r - inset, paint)
    paint.shader = null
    if (ring) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px * AVATAR_RING_WIDTH
        paint.color = AndroidColor.WHITE
        canvas.drawCircle(r, r, r - paint.strokeWidth / 2f, paint)
        paint.style = Paint.Style.FILL
    }
    if (photo != null) return bitmap
    val character = face?.picture
    if (character != null) {
        val inside = r - inset - (if (ring) px * AVATAR_RING_WIDTH else 0f)
        drawCharacter(canvas, character, r, inside, if (dim) DIM_DISC_ALPHA else OPAQUE)
        return bitmap
    }
    paint.color = AndroidColor.WHITE
    if (dim) paint.alpha = DIM_TEXT_ALPHA
    paint.textSize = (px - 2 * inset) * AVATAR_TEXT_SCALE
    paint.typeface = Typeface.DEFAULT_BOLD
    paint.textAlign = Paint.Align.CENTER
    val initial = avatarInitial(name)
    canvas.drawText(initial, r, r - (paint.descent() + paint.ascent()) / 2f, paint)
    return bitmap
}

private const val OPAQUE = 255

/** Their character, head and shoulders inside the disc of radius [inside] centred at [r], in place of the initial. */
private fun drawCharacter(canvas: Canvas, character: Bitmap, r: Float, inside: Float, alpha: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val scale = inside * 2 / character.width
    paint.shader = BitmapShader(character, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate(r - inside, r - inside) })
    }
    paint.alpha = alpha
    canvas.drawCircle(r, r, inside, paint)
}

@Composable
internal fun SignedOut() {
    val context = LocalContext.current
    Empty(R.drawable.ic_widget_lock, str(R.string.p_open_okiddo), str(
        R.string.p_sign_in_to_see_your_family_here,
    ), openApp(context, null, null))
}
