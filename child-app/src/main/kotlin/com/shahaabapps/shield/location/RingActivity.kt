package com.shahaabapps.shield.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkSky
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.SystemBarIcons
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

// The ring page is always the blue sky with white on it. The names are from the older navy and gold look.
private val NAVY_DEEP = Color(0xFF14213D)
private val NAVY = Color(0xFF2F6BE6)
private val NAVY_BORDER = Color(0x66FFFFFF)
private val GOLD = Color.White
private val SUBTITLE = Color(0xFFE6EEFF)
private val GREEN = Color(0xFFB9F5D8)

/**
 * Full-screen alarm shown when the parent rings the device (Shield prototype
 * screen 5, "Parent is ringing"). Behaves like a standard alarm: it appears over
 * the lock screen and the ring is silenced by the on-screen button, the volume
 * keys, or the power button (screen off). Tapping "I'm okay" stops the alarm and
 * shows a confirmation; Done closes the screen.
 */
@AndroidEntryPoint
class RingActivity : ComponentActivity() {
    // The language chosen in Settings, and its reading direction; nothing else about the screen changes.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppText.wrap(newBase))
    }

    @Inject lateinit var ringController: RingController

    private var message by mutableStateOf("")
    /** Changes with every ring, so a new ring never shows the last one's "okay" screen. */
    private var ringId by mutableIntStateOf(0)

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) dismiss()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showWhenLockedAndTurnScreenOn()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        message = intent?.getStringExtra(EXTRA_MESSAGE).orEmpty()

        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))

        setContent {
            LighthouseType {
                SystemBarIcons(lightBackground = false)
                key(ringId) {
                    RingScreen(
                        message = message,
                        onStopRinging = { stopRinging() },
                        onSnooze = { snooze() },
                        onDone = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        message = intent.getStringExtra(EXTRA_MESSAGE).orEmpty()
        ringId++
    }

    // Volume keys silence the ring (like a normal alarm) and close the screen.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            -> { dismiss(); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    /** Silence the alarm but keep the screen up so the child sees the confirmation. */
    private fun stopRinging() {
        ringController.dismiss()
    }

    /** Silence the alarm and close the screen (hardware-button stop). */
    private fun dismiss() {
        stopRinging()
        finish()
    }

    private fun snooze() {
        ringController.snooze()
        finish()
    }

    private fun showWhenLockedAndTurnScreenOn() {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(screenOffReceiver) }
    }

    companion object {
        const val EXTRA_MESSAGE = "ring_message"

        fun intent(context: Context, message: String): Intent =
            Intent(context, RingActivity::class.java)
                .putExtra(EXTRA_MESSAGE, message)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

@Composable
private fun RingScreen(
    message: String,
    onStopRinging: () -> Unit,
    onSnooze: () -> Unit,
    onDone: () -> Unit,
) {
    var acknowledged by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OkSky)
            .padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(str(R.string.k_okiddo_kids_2), color = GOLD, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

        Beacon(ringing = !acknowledged)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (acknowledged) str(R.string.k_they_know_youre_okay) else str(R.string.k_your_family_is_looking_for_you),
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 32.sp,
                letterSpacing = (-0.7).sp,
                textAlign = TextAlign.Center,
            )
            Text(
                when {
                    acknowledged -> str(R.string.k_we_stopped_the_alarm_and_let_your)
                    message.isNotBlank() -> message
                    else -> str(R.string.k_your_phone_is_ringing_loudly_even)
                },
                color = SUBTITLE,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        if (acknowledged) {
            GoldButton(text = str(R.string.k_done), onClick = onDone)
        } else {
            GoldButton(
                text = str(R.string.k_im_okay_stop_ringing),
                onClick = { acknowledged = true; onStopRinging() },
            )
            OutlineButton(text = str(R.string.k_snooze_5_minutes), icon = { tint ->
                Icon(Icons.Filled.Snooze, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }, onClick = onSnooze)
        }
    }
}

@Composable
private fun Beacon(ringing: Boolean) {
    // Reads the system animation setting on every Android version.
    val reduceMotion = rememberReducedMotion()
    val progress = if (ringing && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "ripple")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rippleProgress",
        ).value
    } else {
        0f
    }

    Box(modifier = Modifier.size(260.dp), contentAlignment = Alignment.Center) {
        if (ringing && !reduceMotion) {
            Ripple(progress)
            Ripple((progress + 0.5f) % 1f)
        } else if (ringing) {
            // Reduced motion: a single still ring.
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .border(3.dp, GOLD.copy(alpha = 0.25f), CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(CircleShape)
                .background(NAVY)
                .border(4.dp, if (ringing) GOLD else GREEN, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (ringing) Icons.Filled.NotificationsActive else Icons.Filled.Check,
                contentDescription = null,
                tint = if (ringing) GOLD else GREEN,
                modifier = Modifier.size(56.dp),
            )
        }
    }
}

/** One expanding, fading gold ring. [p] runs 0→1: scales 0.6→1.25 and fades 0.55→0. */
@Composable
private fun Ripple(p: Float) {
    Box(
        modifier = Modifier
            .size(220.dp)
            .scale(0.6f + p * 0.65f)
            .border(3.dp, GOLD.copy(alpha = (0.55f * (1f - p)).coerceAtLeast(0f)), CircleShape),
    )
}

@Composable
private fun GoldButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(GOLD)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = NAVY_DEEP, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun OutlineButton(
    text: String,
    icon: @Composable (tint: Color) -> Unit,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.5.dp, NAVY_BORDER, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon(Color.White)
            Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
