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
import com.shahaabapps.core.ui.theme.OkType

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
            Text("Okiddo", style = OkType.pageTitle, color = NAVY, modifier = Modifier.semantics { heading() })
            Text(
                "Time, apps and places for your children, in one calm place.",
                color = LABEL,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            )
            AuthButton(text = "Create an account", enabled = true, loading = false, onClick = onCreateAccount)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SOFT)
                    .clickable(role = Role.Button, onClick = onSignIn),
                contentAlignment = Alignment.Center,
            ) {
                Text("I already have an account", color = TITLE_INK, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                "Setting up a child's phone? Open the Okiddo Kids app on it.",
                color = LABEL,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private val SOFT = Color(0xFFEEF2FA)
