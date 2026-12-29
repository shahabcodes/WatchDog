package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.watchdog.feature.guide.GuideWords

/** Shield's block screen on the child's phone, with the gold "ask" pill. */
@Composable
internal fun ChildViewArt(reduced: Boolean) {
    val p = loop(reduced, 1400, hold = 0f, reverse = true, easing = FastOutSlowInEasing)
    PhoneOutline(136.dp, 164.dp) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 6.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Night)
                .padding(8.dp),
        ) {
            Icon(Icons.Filled.HourglassBottom, contentDescription = null, tint = Gold, modifier = Modifier.size(24.dp))
            Text(GuideWords.of("Time's up"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text("for YouTube", color = Lilac, fontSize = 10.sp, maxLines = 1)
            Text(
                GuideWords.of("Ask for 15 more minutes"),
                color = NavyDeep,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .graphicsLayer {
                        val s = 1f + 0.05f * p.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(Gold)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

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
