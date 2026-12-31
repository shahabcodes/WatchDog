package com.shahaabapps.watchdog.ui.shell

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.widget.WidgetApp
import com.shahaabapps.watchdog.widget.WidgetChild
import com.shahaabapps.watchdog.widget.WidgetRequest
import com.shahaabapps.watchdog.widget.WidgetSnapshot
import com.shahaabapps.watchdog.widget.WidgetStore
import com.shahaabapps.watchdog.widget.appListLine
import com.shahaabapps.watchdog.widget.seenLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the widgets would show right now: the family's own data, and the map picture of the first child found. */
internal class WidgetLook(val snapshot: WidgetSnapshot, val map: Bitmap?) {
    val located: WidgetChild? get() = snapshot.children.firstOrNull { it.latitude != null }
}

/**
 * What the widgets were last given, while that is still fresh: an ask answered long ago is not an ask. Null
 * otherwise, and then the page only says what each widget is. It never fetches: what a refresh keeps on the
 * phone is for a widget that is placed, and is cleared by the widgets' own refresh.
 */
@Composable
internal fun widgetLook(context: Context): State<WidgetLook?> = produceState<WidgetLook?>(null, context) {
    val kept = withContext(Dispatchers.IO) { look(context.applicationContext) }
    value = kept?.takeIf { System.currentTimeMillis() - it.snapshot.updatedAtMillis < FRESH_MS }
}

private fun look(app: Context): WidgetLook? {
    val snapshot = WidgetStore.load(app).takeIf { it.signedIn } ?: return null
    val child = snapshot.children.firstOrNull { it.latitude != null }
    return WidgetLook(snapshot, child?.let { WidgetStore.loadMap(app, it.id) })
}

/** The Asks widget: the newest ask with its two answers, or "All caught up". It is a picture: nothing in it can be tapped. */
@Composable
internal fun AsksPreview(asks: List<WidgetRequest>) {
    PreviewCard(str(R.string.py_widget_asks)) {
        val ask = asks.firstOrNull()
        if (ask == null) {
            Text(str(R.string.p_all_caught_up), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            return@PreviewCard
        }
        PreviewLine(leading = { ChildFace(ask.childName, ask.kidKey, size = 40.dp) }) {
            val words = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = OkWeight.Title)) { append(ask.childName) }
                append(" ")
                append(ask.text)
            }
            Text(words, style = OkType.body, color = MaterialTheme.colorScheme.onSurface)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clearAndSetSemantics { },
        ) {
            PreviewButton(str(R.string.p_not_now), AppTheme.colors.softButton, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            PreviewButton(str(R.string.p_approve), AppTheme.colors.primary, AppTheme.colors.onPrimary, Modifier.weight(1f))
        }
    }
}

/** The Map widget: the map with the child on it, then their name, when they were seen and the battery. */
@Composable
internal fun MapPreview(child: WidgetChild, map: Bitmap?) {
    PreviewCard(str(R.string.py_widget_map)) {
        if (map != null) {
            Image(
                bitmap = map.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(bottom = 10.dp).fillMaxWidth().height(110.dp).clip(RoundedCornerShape(16.dp)),
            )
        }
        PreviewLine(leading = { ChildFace(child.name, child.kidKey, size = 40.dp) }) {
            Text(child.name, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
            val battery = if (child.batteryPercent > 0) str(R.string.pb_battery_x, child.batteryPercent) else null
            val line = listOfNotNull(seenLine(child, narrow = false), battery).joinToString(str(R.string.family_comma))
            Text(line, style = PREVIEW_LINE, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** The New apps widget: the newest few, each with whose phone it is on. */
@Composable
internal fun NewAppsPreview(apps: List<WidgetApp>) {
    PreviewCard(str(R.string.py_widget_new_apps)) {
        if (apps.isEmpty()) {
            Text(str(R.string.p_no_apps_installed_in_the_last_14), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            apps.take(APPS_SHOWN).forEach { app ->
                PreviewLine(leading = { AppIcon(app.icon, app.label, size = 40.dp) }) {
                    Text(app.label, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                    val line = if (app.pending) str(R.string.qu_x_to_review, app.childName) else appListLine(app, narrow = false)
                    Text(line, style = PREVIEW_LINE, color = AppTheme.colors.secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(title, style = PREVIEW_TITLE, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

@Composable
private fun PreviewLine(leading: @Composable () -> Unit, words: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        leading()
        Column(Modifier.weight(1f)) { words() }
    }
}

@Composable
private fun PreviewButton(text: String, ground: Color, ink: Color, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(ground).heightIn(min = 44.dp).padding(horizontal = 8.dp),
    ) {
        Text(text, style = PREVIEW_TITLE, color = ink, textAlign = TextAlign.Center, modifier = Modifier.wrapContentHeight())
    }
}

private val PREVIEW_TITLE = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = OkWeight.Title)
private val PREVIEW_LINE = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp)
private const val APPS_SHOWN = 3

/** What the widgets last showed is taken as still true for this long: they are refreshed every half hour. */
private const val FRESH_MS = 30 * 60_000L
