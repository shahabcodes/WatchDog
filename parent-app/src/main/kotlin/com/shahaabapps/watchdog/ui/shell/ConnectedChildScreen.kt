package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.OkSky
import com.shahaabapps.core.ui.components.OkSkySecond
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.BrandMark
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.LottieAnim

/** "Leo is connected": shown once, right after the first child is paired. */
@Composable
internal fun ConnectedChildScreen(childName: String?, onRules: () -> Unit, onContinue: () -> Unit, onTour: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OkSky)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // The mark, with a one-time tick and confetti burst over it.
        var celebrating by remember { mutableStateOf(true) }
        Box(modifier = Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            BrandMark(size = 132.dp)
            androidx.compose.animation.AnimatedVisibility(
                visible = celebrating,
                exit = fadeOut(),
            ) {
                LottieAnim(
                    anim = Anim.CONFETTI_CHECK,
                    loop = false,
                    onFinished = { celebrating = false },
                    modifier = Modifier.size(220.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                childName?.ifBlank { null }?.let { str(R.string.pc_x_is_connected, it) } ?: str(R.string.pc_your_child_is_connected),
                style = OkType.headline,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.p_okiddo_kids_is_running_on_their),
                style = OkType.body,
                color = OkSkySecond,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        SkyButton(str(R.string.pq_set_the_first_rules), filled = true, onClick = onRules)
        SkyButton(str(R.string.p_show_me_how_it_works), filled = false, onClick = onTour)
        Text(
            str(R.string.pq_later_go_home),
            style = OkType.button,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(Shapes.mainButton)
                .clickable(role = Role.Button, onClick = onContinue)
                .padding(vertical = 12.dp),
        )
    }
}

/** A button on the sky: white with blue words, or see-through white with white words. */
@Composable
private fun SkyButton(text: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(Shapes.mainButton)
            .background(if (filled) Color.White else Color.White.copy(alpha = 0.2f))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(text, style = OkType.button, color = if (filled) SKY_INK else Color.White)
    }
}

private val SKY_INK = Color(0xFF1B4FCC)
