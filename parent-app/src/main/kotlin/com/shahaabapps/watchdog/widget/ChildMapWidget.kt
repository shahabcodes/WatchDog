package com.shahaabapps.watchdog.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import androidx.glance.unit.ColorProvider as FixedColor

/** An old location's "Seen" line: a light amber that reads on the dark scrim. */
private val Amber = FixedColor(Color(0xFFFFC266))

/** Most characters of the name in the bottom row, by widget size. */
private const val NARROW_NAME_CHARS = 10
private const val NAME_CHARS = 14
private const val LARGE_NAME_CHARS = 18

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
            val child = shownChild(snapshot.children, WidgetStore.mapChildId(context))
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
    val pickers = showChildPickers(narrow, kids.size)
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
                contentDescription = child?.let { str(R.string.p_map_of_where_x_was_last_seen, it.name) } ?: str(R.string.p_map),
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
                                .semantics { contentDescription = if (k.id == child?.id) str(
                                    R.string.p_x_shown,
                                    k.name,
                                ) else str(R.string.p_show_x, k.name) },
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
                            str(R.string.p_watch_dog),
                            modifier = GlanceModifier.background(ImageProvider(R.drawable.widget_glass_pill)).padding(
                                horizontal = 10.dp,
                                vertical = 5.dp,
                            ),
                            style = TextStyle(color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                if (!narrow) {
                    IconButton(
                        R.drawable.ic_widget_refresh,
                        str(R.string.p_refresh),
                        actionRunCallback<RefreshAction>(),
                        White,
                        R.drawable.widget_glass_circle,
                        34,
                    )
                }
                if (kids.size > 1 && !pickers) {
                    IconButton(
                        R.drawable.ic_widget_chevron_right, str(R.string.p_show_next_child), actionRunCallback<NextChildAction>(),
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
                    !snapshot.signedIn -> Text(
                        str(R.string.p_open_okiddo_to_sign_in),
                        style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        maxLines = 2,
                    )
                    child == null -> Text(
                        str(R.string.p_no_children_linked_yet),
                        style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        maxLines = 2,
                    )
                    else -> {
                        Avatar(child.name, child.kidKey, if (narrow) 26 else if (large) 44 else 38)
                        Spacer(GlanceModifier.width(if (narrow) 8.dp else 10.dp))
                        // The name takes what's left and is shortened to fit, so the
                        // battery pill always keeps its place.
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                fitName(child.name, if (narrow) NARROW_NAME_CHARS else if (large) LARGE_NAME_CHARS else NAME_CHARS),
                                style = TextStyle(
                                    color = White,
                                    fontSize = if (narrow) 14.sp else if (large) 19.sp else 17.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.fillMaxWidth(),
                            )
                            // When the location was taken (not when the widget last
                            // refreshed), as a clock time that stays true between redraws;
                            // amber once it's over 10 minutes old, as in the app.
                            Text(
                                seenLine(child, narrow),
                                style = TextStyle(
                                    color = if (isLocationStale(child)) Amber else WhiteSoft,
                                    fontSize = if (narrow) 11.sp else 12.sp,
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.fillMaxWidth(),
                            )
                        }
                        if (!narrow && child.batteryPercent > 0) Battery(child)
                        if (!narrow) {
                            IconButton(R.drawable.ic_widget_chevron_right, str(
                                R.string.p_open_map,
                            ), openMap, White, R.drawable.widget_glass_circle, 30)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Battery(child: WidgetChild) {
    val color = if (isBatteryLow(child)) FixedColor(Color(0xFFFF8A8A)) else White
    Row(
        modifier = GlanceModifier
            .background(ImageProvider(R.drawable.widget_glass_pill))
            .padding(start = 6.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
            .semantics {
                contentDescription = batteryDescription(child)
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
