package com.shahaabapps.watchdog.feature.usage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkToastBar
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.hueOf
import kotlinx.coroutines.delay

/** How long the loader runs before it says the rules are slow to come. */
private const val SLOW_AFTER_MS = 8_000L

/** Shown instead of the controls until the app's rule has really loaded. */
@Composable
internal fun RuleLoading() {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_AFTER_MS)
        slow = true
    }
    PawLoading(label = str(R.string.p_loading_this_apps_rule))
    if (slow) {
        Text(
            str(R.string.p_this_is_taking_a_while_check_your),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A quiet note: an icon and a sentence on soft grey. */
@Composable
internal fun PageNote(text: String, icon: ImageVector = OkIcons.Phone) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppTheme.colors.soft).padding(16.dp, 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = hueOf(icon).ink(AppTheme.colors.dark), modifier = Modifier.size(26.dp))
        Text(text, style = NOTE_WORDS, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
    }
}

/** One row of the list at the foot of an app's page. */
internal class MoreRow(val icon: ImageVector, val title: String, val line: String, val onClick: () -> Unit)

/**
 * The plain rows at the foot of an app's page ("15 minutes now", "Screenshots of
 * this app"): an icon in a tinted square, a name over one line, and an arrow. At
 * least 68 tall, with a hairline between them that starts after the icon.
 */
@Composable
internal fun MoreRows(rows: List<MoreRow>) {
    val dark = AppTheme.colors.dark
    Column {
        rows.forEachIndexed { index, row ->
            if (index > 0) Box(Modifier.padding(start = 60.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = row.onClick)
                    .heightIn(min = 68.dp)
                    .padding(start = 7.dp, top = 10.dp, bottom = 10.dp),
            ) {
                val hue = hueOf(row.icon)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(hue.fill(dark)),
                ) {
                    Icon(row.icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(start = 21.dp, end = 14.dp)) {
                    Text(row.title, style = ROW_TITLE, color = MaterialTheme.colorScheme.onBackground)
                    if (row.line.isNotBlank()) {
                        Text(row.line, style = ROW_LINE, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** "Remove every rule for this app": a quiet line of words, centred. It asks first. */
@Composable
internal fun RemoveLink(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            str(R.string.py_remove_every_rule_for_this_app),
            style = OkType.label,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
    }
}

private val NOTE_WORDS = OkType.small.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
private val ROW_TITLE = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp)
private val ROW_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)

private const val NOTE_IN_MS = 260
private const val NOTE_OUT_MS = 160
private val NOTE_RISE = 20.dp
private val NOTE_EASING = CubicBezierEasing(0.3f, 1.4f, 0.4f, 1f)
private val NOTE_HEIGHT = 62.dp

/**
 * What a change just did ("YouTube: 15 min a day"), with Undo where it can be taken back: the app's own
 * note, here over the page's cover. A new one pops in over the last; with animations off it is just there.
 */
@Composable
internal fun RuleNote(notice: RuleNotice?, onUndo: (RuleNotice) -> Unit, modifier: Modifier = Modifier) {
    // The bar keeps the last note's words while it fades out.
    var drawn by remember { mutableStateOf<RuleNotice?>(null) }
    val shown = remember { Animatable(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(notice) {
        if (notice == null) {
            if (!still) shown.animateTo(0f, tween(NOTE_OUT_MS))
            shown.snapTo(0f)
            drawn = null
        } else {
            drawn = notice
            shown.snapTo(if (still) 1f else 0f)
            shown.animateTo(1f, tween(NOTE_IN_MS, easing = NOTE_EASING))
        }
    }
    val note = drawn ?: return
    OkToastBar(
        text = note.message,
        action = if (note.undo != null) str(R.string.p_undo) else null,
        // A note on its way out can't be undone twice.
        onAction = { if (note === notice) onUndo(note) },
        minHeight = NOTE_HEIGHT,
        modifier = modifier.graphicsLayer {
            translationY = (1f - shown.value) * NOTE_RISE.toPx()
            alpha = shown.value.coerceIn(0f, 1f)
        },
    )
}
