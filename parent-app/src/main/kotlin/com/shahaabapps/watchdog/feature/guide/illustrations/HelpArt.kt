package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.feature.guide.GuideWords
import com.shahaabapps.watchdog.ui.shell.LocalCurrentKidKey

/** What the child sees when an app's time is used up: their face with the app on it, what happened, and the ask button. */
@Composable
internal fun ChildViewArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 1400, hold = 0f, reverse = true, easing = FastOutSlowInEasing)
    Art(width = 360.dp, scale = CLOSED_SCALE) {
        ArtCard {
            Box(Modifier.align(Alignment.CenterHorizontally)) {
                ChildFace(name, LocalCurrentKidKey.current, size = 76.dp, ring = 3.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 10.dp, y = 4.dp)
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(AppTheme.colors.card)
                        .padding(2.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(CLOSED_APP),
                ) {
                    Icon(OkIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                GuideWords.of("That's all your YouTube for today"),
                style = OkType.sheetTitle.copy(fontSize = 21.sp, lineHeight = 25.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            OkButton(
                GuideWords.of("Ask for 15 more minutes"),
                onClick = {},
                big = false,
                modifier = Modifier.graphicsLayer {
                    val s = 1f + ASK_SWELL * p.value
                    scaleX = s
                    scaleY = s
                },
            )
        }
    }
}

/** The closed screen has a face, two lines and a button: drawn a little smaller than the other pictures. */
private const val CLOSED_SCALE = 0.62f
private const val ASK_SWELL = 0.03f

/** The red of the app that was closed, on the child's face. */
private val CLOSED_APP = Color(0xFFE8513B)

/** A wrench over a location pin that crossfades from LocationOff to LocationOn. */
@Composable
internal fun TroubleshootingArt(reduced: Boolean) {
    val p = loop(reduced, 2400, reverse = true, easing = FastOutSlowInEasing)
    Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(100.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)))
        Icon(
            Icons.Filled.LocationOff,
            contentDescription = null,
            tint = Warn,
            modifier = Modifier.size(58.dp).graphicsLayer { alpha = 1f - p.value },
        )
        Icon(
            Icons.Filled.LocationOn,
            contentDescription = null,
            tint = SuccessOnNavy,
            modifier = Modifier.size(58.dp).graphicsLayer { alpha = p.value },
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(44.dp)
                .graphicsLayer { rotationZ = -20f + 40f * p.value }
                .clip(CircleShape)
                .background(Gold),
        ) {
            Icon(Icons.Filled.Build, contentDescription = null, tint = NavyDeep, modifier = Modifier.size(24.dp))
        }
    }
}
