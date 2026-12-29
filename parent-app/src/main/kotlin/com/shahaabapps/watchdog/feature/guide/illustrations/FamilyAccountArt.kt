package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.GrownUpCharacter
import com.shahaabapps.core.ui.components.GrownUpFigure
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.HueCoral
import com.shahaabapps.watchdog.feature.focus.HueGreen
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.IconHue
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.RuleRow
import com.shahaabapps.watchdog.feature.guide.GuideWords
import com.shahaabapps.watchdog.feature.home.askSentence
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.security.CodeTiles
import com.shahaabapps.watchdog.feature.security.NumberKey
import com.shahaabapps.watchdog.ui.shell.GroupTitle
import com.shahaabapps.watchdog.ui.shell.LocalCurrentKidKey

/** Three rows of the Inbox arriving in turn: an arrival, an ask, a protection that changed. */
@Composable
internal fun AlertsArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 3600)
    val ask = TimeRequest(kind = RequestKind.MORE_TIME, appLabel = "YouTube", minutes = SAMPLE_ASK_MINUTES)
    val rows = listOf(
        AlertRow(OkIcons.Pin, HueGreen, str(R.string.pb_x_arrived_at_x, name, str(R.string.p_school)), ARRIVED_AT),
        AlertRow(OkIcons.Bell, HueYellow, "$name ${askSentence(ask)}", ASKED_AT),
        AlertRow(OkIcons.Shield, HueCoral, GuideWords.of("Okiddo Kids protection changed"), CHANGED_AT),
    )
    Art(width = 400.dp) {
        ListCard {
            rows.forEachIndexed { i, row ->
                if (i > 0) RuleDivider()
                RuleRow(
                    icon = row.icon,
                    hue = row.hue,
                    title = row.title,
                    subtitle = null,
                    modifier = Modifier.graphicsLayer { alpha = (p.value * ROWS_IN_A_LOOP - i).coerceIn(0f, 1f) },
                ) {
                    Text(clock(row.minute), style = OkType.small, color = AppTheme.colors.secondaryLabel, maxLines = 1)
                }
            }
        }
    }
}

private class AlertRow(val icon: ImageVector, val hue: IconHue, val title: String, val minute: Int)

private const val SAMPLE_ASK_MINUTES = 15

/** 8:05 AM, 4:40 PM and 6:15 PM, as minutes of the day. */
private const val ARRIVED_AT = 8 * 60 + 5
private const val ASKED_AT = 16 * 60 + 40
private const val CHANGED_AT = 18 * 60 + 15

/** Each row takes a quarter of the loop to arrive; the last quarter shows all three. */
private const val ROWS_IN_A_LOOP = 4f

/** Two parents linked to one child, each drawn as the app draws them. */
@Composable
internal fun ManageChildrenArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 1200, hold = 0f)
    Box(Modifier.size(250.dp, 150.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val child = Offset(190.dp.toPx(), 75.dp.toPx())
            val on = 6.dp.toPx()
            val off = 5.dp.toPx()
            listOf(Offset(40.dp.toPx(), 40.dp.toPx()), Offset(40.dp.toPx(), 110.dp.toPx())).forEach { parent ->
                drawLine(
                    Gold,
                    parent,
                    child,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(on, off), phase = -p.value * (on + off)),
                )
            }
        }
        ParentFace(GrownUpCharacter.NADIA, Modifier.offset(16.dp, 16.dp))
        ParentFace(GrownUpCharacter.DAD, Modifier.offset(16.dp, 86.dp))
        ChildFace(name, LocalCurrentKidKey.current, Modifier.offset(156.dp, 41.dp), size = 68.dp, ring = 3.dp)
    }
}

/** A parent's character in a white-edged circle, as a child's face is drawn. */
@Composable
private fun ParentFace(character: GrownUpCharacter, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White)
            .padding(2.dp)
            .clip(CircleShape)
            .background(NavyLight),
    ) {
        GrownUpFigure(width = 44.dp, character = character)
    }
}

/** Settings' Look (the choice stepping across) and Text size, as Settings draws them. */
@Composable
internal fun SettingsArt(reduced: Boolean) {
    val p = loop(reduced, 4500, hold = 0f)
    val index by remember(p) { derivedStateOf { (p.value * LOOKS).toInt().coerceIn(0, LOOKS - 1) } }
    Art(width = 440.dp, scale = SETTINGS_SCALE) {
        ArtCard {
            GroupTitle(str(R.string.px_look))
            CupertinoSegmentedControl(
                options = listOf(
                    str(R.string.settings_language_auto),
                    str(com.shahaabapps.core.ui.R.string.ui_theme_light),
                    str(com.shahaabapps.core.ui.R.string.ui_theme_dark),
                ),
                selectedIndex = index,
                onSelect = {},
                modifier = Modifier.fillMaxWidth(),
            )
            GroupTitle(str(R.string.settings_text_size))
            CupertinoSegmentedControl(
                options = listOf(str(R.string.settings_text_normal), str(R.string.settings_text_large)),
                selectedIndex = 0,
                onSelect = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Two choices with their names are tall: drawn a little smaller than the other pictures. */
private const val SETTINGS_SCALE = 0.6f

/** Auto, Light and Dark. */
private const val LOOKS = 3

/** The two-step code being typed: the tiles filling in over a row of the number keys. */
@Composable
internal fun SecurityArt(reduced: Boolean) {
    val p = loop(reduced, 3000)
    val typed by remember(p) { derivedStateOf { if (reduced) SAMPLE_CODE.length else (p.value * (SAMPLE_CODE.length + 2)).toInt() } }
    val ink = MaterialTheme.colorScheme.onBackground
    Art(width = 380.dp) {
        CodeTiles(SAMPLE_CODE.take(typed))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("1", "2", "3").forEach { key ->
                    NumberKey(height = KEY_HEIGHT, enabled = false, onClick = {}, modifier = Modifier.weight(1f)) {
                        Text(key, color = ink, fontSize = 25.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Four of the six numbers: the picture stops with the code half typed. */
private const val SAMPLE_CODE = "4829"
private val KEY_HEIGHT = 52.dp

/** A six-line diagnostics log with red, amber and grey level dots, written line by line. */
@Composable
internal fun DiagnosticsArt(reduced: Boolean) {
    val p = loop(reduced, 3000)
    val levels = listOf(Destructive, Grey, LogAmber, Grey, Grey, LogAmber)
    val widths = listOf(0.9f, 0.65f, 0.8f, 0.5f, 0.72f, 0.6f)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(250.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        levels.forEachIndexed { i, dot ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = (p.value * 7f - i).coerceIn(0f, 1f) },
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
                Text("12:0${9 - i}", color = Subtitle, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth(widths[i])
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f)),
                )
            }
        }
    }
}
