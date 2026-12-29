package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkActionTile
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.ChildCardText
import com.shahaabapps.watchdog.feature.home.ChildCards
import com.shahaabapps.watchdog.feature.overview.PhoneStat
import com.shahaabapps.watchdog.feature.overview.tempShort
import com.shahaabapps.watchdog.ui.shell.Hue
import com.shahaabapps.watchdog.ui.shell.LocalCurrentKidKey

/** Home in small: the child's card, saying where they are and the time left, over the Menu button. */
@Composable
internal fun HomeArt(name: String) {
    val card = ChildCardText(
        key = LocalCurrentKidKey.current,
        name = name,
        second = str(R.string.p_at_home),
        third = str(R.string.pa_x_left, shortDuration(SAMPLE_LEFT_MINUTES)),
        asking = false,
        asleep = false,
    )
    Art(width = 380.dp, scale = HOME_SCALE) {
        ChildCards(listOf(card), onOpen = {})
        MenuPillArt()
    }
}

/** Home's card and the Menu button together are tall: drawn a little smaller than the other pictures. */
private const val HOME_SCALE = 0.62f
private const val SAMPLE_LEFT_MINUTES = 105

/** Home's four quick actions, as Home draws them; Ring swells gently. */
@Composable
internal fun QuickActionsArt(reduced: Boolean) {
    val p = loop(reduced, 1400, hold = 0f, reverse = true, easing = FastOutSlowInEasing)
    val dark = AppTheme.colors.dark
    Art(width = 400.dp) {
        ArtCard {
            Row(Modifier.fillMaxWidth()) {
                QuickTile(str(R.string.p_give_time), OkIcons.Clock, ChildColor.BLUE, dark)
                QuickTile(
                    str(R.string.p_ring),
                    OkIcons.Bell,
                    ChildColor.CORAL,
                    dark,
                    Modifier.graphicsLayer {
                        val s = 1f + RING_SWELL * p.value
                        scaleX = s
                        scaleY = s
                    },
                )
                QuickTile(str(R.string.p_close_apps), OkIcons.Moon, ChildColor.VIOLET, dark)
                QuickTile(str(R.string.p_see_screen), OkIcons.Screen, ChildColor.GREEN, dark)
            }
        }
    }
}

private const val RING_SWELL = 0.08f

@Composable
private fun RowScope.QuickTile(label: String, icon: ImageVector, color: ChildColor, dark: Boolean, modifier: Modifier = Modifier) {
    OkActionTile(label, icon, fill = color.from(dark), ink = color.ink(dark), onClick = {}, modifier = modifier.weight(1f))
}

/** The Phone page's battery and temperature tiles. */
@Composable
internal fun PhoneHealthArt() {
    val dark = AppTheme.colors.dark
    Art(width = 400.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            PhoneStat(
                icon = OkIcons.Battery,
                tint = Hue.GREEN.ink(dark),
                value = "82%",
                lines = listOf(str(R.string.p_on_battery), str(R.string.px_last_charged_x, str(R.string.p_x_h_ago_2, 2))),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            PhoneStat(
                icon = OkIcons.Temperature,
                tint = Hue.CORAL.ink(dark),
                value = tempShort(SAMPLE_TEMP_TENTHS),
                lines = listOf(str(R.string.p_normal), str(R.string.px_highest_today_x, tempShort(SAMPLE_PEAK_TENTHS))),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

private const val SAMPLE_TEMP_TENTHS = 310
private const val SAMPLE_PEAK_TENTHS = 340

/** Three tilted screenshots; the front one flashes like a fresh capture. */
@Composable
internal fun ScreenCaptureArt(reduced: Boolean) {
    val p = loop(reduced, 2200)
    Box(Modifier.size(220.dp, 160.dp), contentAlignment = Alignment.Center) {
        listOf(Triple(-6f, -30.dp, 0.45f), Triple(6f, 30.dp, 0.65f)).forEach { (angle, dx, a) ->
            Box(
                Modifier
                    .offset(x = dx)
                    .graphicsLayer { rotationZ = angle }
                    .size(78.dp, 136.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = a)),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(78.dp, 136.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White),
        ) {
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(6.dp)).background(NavyLight.copy(alpha = 0.35f)))
                Box(Modifier.fillMaxWidth(0.8f).height(5.dp).clip(CircleShape).background(FieldLine))
                Box(Modifier.fillMaxWidth(0.6f).height(5.dp).clip(CircleShape).background(FieldLine))
            }
            Icon(Icons.Filled.Screenshot, contentDescription = null, tint = Navy, modifier = Modifier.padding(top = 34.dp).size(26.dp))
            // Capture flash: bright for the first sixth of the loop, then gone.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val v = p.value
                        alpha = if (v < 0.16f) (1f - v / 0.16f) * 0.9f else 0f
                    }
                    .background(Color.White),
            )
        }
        Text(
            str(R.string.pa_just_now),
            color = NavyDeep,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 34.dp, bottom = 6.dp)
                .clip(CircleShape)
                .background(Gold)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
