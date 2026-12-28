package com.shahaabapps.watchdog.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R

/** Signed out: the mark on its sky, then what the app is for and the two ways in. */
@Composable
internal fun WelcomeScreen(onCreateAccount: () -> Unit, onSignIn: () -> Unit) {
    Column(Modifier.fillMaxSize().background(AUTH_SKY)) {
        Box(Modifier.fillMaxWidth().weight(1f).statusBarsPadding(), contentAlignment = Alignment.Center) {
            BrandMark(size = 150.dp)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(Color.White)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(str(R.string.p_okiddo), style = OkType.pageTitle, color = NAVY, modifier = Modifier.semantics { heading() })
            Text(
                str(R.string.p_time_apps_and_places_for_your),
                color = LABEL,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            )
            AuthButton(text = str(R.string.p_create_an_account), enabled = true, loading = false, onClick = onCreateAccount)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SOFT)
                    .clickable(role = Role.Button, onClick = onSignIn),
                contentAlignment = Alignment.Center,
            ) {
                Text(str(R.string.p_i_already_have_an_account), color = TITLE_INK, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                str(R.string.p_setting_up_a_childs_phone_open_the),
                color = LABEL,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private val SOFT = Color(0xFFEEF2FA)
