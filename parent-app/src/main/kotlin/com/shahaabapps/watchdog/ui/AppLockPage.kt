package com.shahaabapps.watchdog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.BrandMark
import com.shahaabapps.watchdog.feature.auth.authSky
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import com.shahaabapps.watchdog.ui.shell.ConfirmSheet

/**
 * Okiddo while it is locked: nothing of the family is drawn. The phone is asked at once; "Unlock" asks
 * again. Signing out is the way on for somebody the phone will not let in: the password opens Okiddo then.
 */
@Composable
internal fun AppLockPage(onSignOut: () -> Unit) {
    NavyStatusBar()
    val context = LocalContext.current
    var secure by remember { mutableStateOf(hasScreenLock(context)) }
    var confirmSignOut by remember { mutableStateOf(false) }
    // Asked by itself once each time Okiddo comes on screen; after "no" it waits for "Unlock".
    var asked by remember { mutableStateOf(false) }
    val ask = rememberPhoneCheck(str(R.string.al_unlock_okiddo)) { if (it) AppLock.passed() }
    LifecycleResumeEffect(Unit) {
        secure = hasScreenLock(context)
        if (secure && !asked) {
            asked = true
            ask()
        }
        onPauseOrDispose { }
    }
    // The phone's own page over Okiddo is not leaving it.
    LifecycleStartEffect(Unit) { onStopOrDispose { if (!AppLock.asking) asked = false } }
    Box(Modifier.fillMaxSize().authSky(dark = AppTheme.colors.dark), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.systemBarsPadding().padding(horizontal = 28.dp).widthIn(max = 420.dp).fillMaxWidth(),
        ) {
            BrandMark(150.dp)
            Text(str(R.string.al_okiddo_is_locked), style = TITLE, color = Color.White, textAlign = TextAlign.Center)
            Text(
                str(if (secure) R.string.al_use_what_unlocks_this_phone else R.string.al_no_screen_lock_any_more),
                style = OkType.body,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.padding(top = 8.dp))
            if (secure) UnlockButton(ask)
            TextButton(onClick = { confirmSignOut = true }) {
                Text(str(R.string.p_sign_out), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (confirmSignOut) {
        ConfirmSheet(
            title = str(R.string.p_sign_out_2),
            message = str(R.string.p_this_phone_stops_getting_alerts_2),
            confirmText = str(R.string.p_sign_out),
            onConfirm = { confirmSignOut = false; onSignOut() },
            onDismiss = { confirmSignOut = false },
            keepText = str(R.string.px_stay_signed_in),
        )
    }
}

/** White: the app's blue button is lost on the blue sky. */
@Composable
private fun UnlockButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = Shapes.mainButton,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = NAVY),
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
    ) {
        Icon(OkIcons.Lock, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(str(R.string.al_unlock), style = OkType.label, color = NAVY)
    }
}

private val NAVY = Color(0xFF14213D)
private val TITLE = OkType.bigNumber.copy(fontSize = 30.sp, lineHeight = 36.sp)
