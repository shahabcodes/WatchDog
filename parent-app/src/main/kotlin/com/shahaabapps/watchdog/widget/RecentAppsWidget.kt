package com.shahaabapps.watchdog.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import androidx.glance.unit.ColorProvider as FixedColor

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

/** The widget colour for an app's state. */
private fun AppTone.color(): FixedColor? = when (this) {
    AppTone.BLOCKED -> Red
    AppTone.REVIEW -> Gold
    AppTone.MUTED -> null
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
                    Empty(R.drawable.ic_widget_apps, str(R.string.p_no_new_apps), null)
                } else {
                    BigNumber(
                        if (toReview > 0) toReview else snapshot.apps.size,
                        if (toReview > 0) str(R.string.p_to_review) else str(R.string.p_new_apps_2),
                        "${first.label} · ${first.childName}",
                        rules(first),
                    )
                }
            }
            snapshot.apps.isEmpty() -> {
                // One message, not the same thing in the header and the body.
                Header(str(R.string.p_new_apps), null)
                Empty(R.drawable.ic_widget_apps, str(R.string.p_nothing_new), str(R.string.p_no_apps_installed_in_the_last_14))
            }
            // 4 x 2: a row of tiles.
            short -> {
                Header(str(R.string.p_new_apps), null, badge = toReview)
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
                                style = TextStyle(
                                    color = Ink,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                appTileLine(app),
                                style = TextStyle(
                                    color = appTone(app).color() ?: Muted,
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
                    str(R.string.p_new_apps),
                    appsSubtitle(narrow, toReview),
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
                                    Text(
                                        app.label,
                                        style = TextStyle(
                                            color = Ink,
                                            fontSize = if (narrow) 13.sp else 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                    )
                                    Text(
                                        appListLine(app, narrow),
                                        style = TextStyle(
                                            color = appListTone(app, narrow).color() ?: Muted,
                                            fontSize = 12.sp,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                if (!narrow) {
                                    when {
                                        app.blocked -> Chip(str(R.string.p_closed), R.drawable.widget_chip_blocked, Red)
                                        app.pending -> Chip(str(R.string.p_review), R.drawable.widget_chip_review, Gold)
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
            Text(
                app.label.take(1).uppercase(),
                style = TextStyle(color = Accent, fontSize = (sizeDp * 0.42f).sp, fontWeight = FontWeight.Bold),
            )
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
