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
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.KidFace
import com.shahaabapps.shield.feature.kid.KidPicture
import com.shahaabapps.shield.ui.SystemBarIcons
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

// The ring page is warm amber while it rings and mint once answered, with dark words on both.
private val INK = Color(0xFF14213D)
private val RING_PAPER = Brush.verticalGradient(listOf(Color(0xFFFFD65C), Color(0xFFFFB23E)))
private val OKAY_PAPER = Brush.verticalGradient(listOf(Color(0xFFD9F7EB), Color(0xFFA9E9D0)))
private val OKAY_GREEN = Color(0xFF1FAF73)
private val SNOOZE_FILL = Color(0x1A14213D)

/** One ring spreads and fades in this long, slowing towards the end (a look only: the alarm's own timing is elsewhere). */
private const val RING_MS = 1800
private val RING_EASE = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/** The badge rocks this far each way, once in this long, while the phone rings. */
private const val WOBBLE_DEGREES = 5f
private const val WOBBLE_MS = 500
private const val WOBBLE_QUARTER = 0.25f

/** The picture at the top is this big where there is room for it. */
private val BEACON_SIZE = 250.dp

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

    @Inject lateinit var authRepository: AuthRepository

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
        // A parent stopped the ring from their phone: nothing is left to answer here.
        lifecycleScope.launch { ringController.endedElsewhere.collect { finish() } }

        // Only a picture: the character the child chose on this phone. Anything wrong with it shows the tick.
        val childKey = authRepository.currentUserIdOrNull()
        val character = childKey?.let { runCatching { KidPicture.character(this, it) }.getOrNull() }

        setContent {
            LighthouseType {
                SystemBarIcons(lightBackground = true)
                key(ringId) {
                    RingScreen(
                        message = message,
                        face = if (childKey != null && character != null) {
                            { KidFace(childKey, character) }
                        } else {
                            null
                        },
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
    /** The child's own face, shown in the ring once they have said they are okay. */
    face: (@Composable () -> Unit)?,
    onStopRinging: () -> Unit,
    onSnooze: () -> Unit,
    onDone: () -> Unit,
) {
    var acknowledged by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (acknowledged) OKAY_PAPER else RING_PAPER)
            .padding(start = 22.dp, end = 22.dp, bottom = 52.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The picture sits high; the words and the buttons sit at the bottom, within reach.
        Spacer(Modifier.height(96.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Beacon(ringing = !acknowledged, face = face)
        }

        Text(
            if (acknowledged) str(R.string.k_they_know_youre_okay) else str(R.string.kv_your_family_is_ringing_you),
            color = INK,
            fontSize = 34.sp,
            fontWeight = OkWeight.Title,
            lineHeight = 36.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            when {
                acknowledged -> str(R.string.kc2_the_ringing_stopped)
                message.isNotBlank() -> "\"$message\""
                else -> str(R.string.kc2_your_phone_is_loud)
            },
            color = INK,
            fontSize = 18.sp,
            lineHeight = 25.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 14.dp),
        )

        if (acknowledged) {
            WhiteButton(text = str(R.string.k_done), onClick = onDone)
        } else {
            WhiteButton(
                text = str(R.string.k_im_okay_stop_ringing),
                onClick = { acknowledged = true; onStopRinging() },
            )
            SoftButton(text = str(R.string.k_snooze_5_minutes), onClick = onSnooze)
        }
    }
}

@Composable
private fun Beacon(ringing: Boolean, face: (@Composable () -> Unit)?) {
    // Reads the system animation setting on every Android version.
    val reduceMotion = rememberReducedMotion()
    val progress = if (ringing && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "ripple")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = RING_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rippleProgress",
        ).value
    } else {
        0f
    }

    // As big as the room it is given, up to [BEACON_SIZE]; everything inside keeps its proportions.
    BoxWithConstraints(
        modifier = Modifier.sizeIn(maxWidth = BEACON_SIZE, maxHeight = BEACON_SIZE).aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        val scale = maxWidth / BEACON_SIZE
        if (ringing && !reduceMotion) {
            // Two rings half a turn apart, each slowing as it spreads.
            Ripple(RING_EASE.transform(progress), scale)
            Ripple(RING_EASE.transform((progress + 0.5f) % 1f), scale)
        } else if (ringing) {
            // Reduced motion: a single still ring.
            Box(
                modifier = Modifier
                    .size(220.dp * scale)
                    .border(5.dp * scale, Color.White.copy(alpha = 0.5f), CircleShape),
            )
        }
        // While it rings the badge rocks a little from side to side, like a bell.
        val tilt = if (ringing && !reduceMotion) wobble() else 0f
        Box(
            modifier = Modifier
                .size(180.dp * scale)
                .rotate(tilt)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.8f))
                .padding(6.dp * scale)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            if (!ringing && face != null) {
                face()
            } else {
                Icon(
                    if (ringing) Icons.Filled.NotificationsActive else Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (ringing) INK else OKAY_GREEN,
                    modifier = Modifier.size(72.dp * scale),
                )
            }
        }
    }
}

/** The badge's lean in degrees: to one side, back through upright to the other, and back, twice a second. */
@Composable
private fun wobble(): Float {
    val transition = rememberInfiniteTransition(label = "wobble")
    val turn = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = WOBBLE_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "wobbleTurn",
    ).value
    return wobbleAt(turn)
}

/** Where the lean is at [turn] (0 to 1) of one rock: upright, +5° a quarter in, -5° three quarters in, upright. */
internal fun wobbleAt(turn: Float): Float {
    val perTurn = WOBBLE_DEGREES / WOBBLE_QUARTER
    return when {
        turn < WOBBLE_QUARTER -> turn * perTurn
        turn < 1f - WOBBLE_QUARTER -> WOBBLE_DEGREES - (turn - WOBBLE_QUARTER) * perTurn
        else -> (turn - 1f) * perTurn
    }
}

/** One expanding, fading white ring. [p] runs 0→1: scales 0.5→1.25 and fades 0.9→0. */
@Composable
private fun Ripple(p: Float, scale: Float) {
    Box(
        modifier = Modifier
            .size(BEACON_SIZE * scale)
            .scale(0.5f + p * 0.75f)
            .border(5.dp * scale, Color.White.copy(alpha = (0.9f * (1f - p)).coerceAtLeast(0f)), CircleShape),
    )
}

@Composable
private fun WhiteButton(text: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressBounce(press)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .clickable(press, LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = INK, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SoftButton(text: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressBounce(press)
            .clip(RoundedCornerShape(18.dp))
            .background(SNOOZE_FILL)
            .clickable(press, LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = INK, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
