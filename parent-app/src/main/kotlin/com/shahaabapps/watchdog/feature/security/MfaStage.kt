package com.shahaabapps.watchdog.feature.security

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.BrandMark
import com.shahaabapps.watchdog.feature.auth.Envelope
import com.shahaabapps.watchdog.feature.auth.MarkMood
import com.shahaabapps.watchdog.feature.auth.SHEET_OVERLAP
import com.shahaabapps.watchdog.feature.auth.TypingMark
import com.shahaabapps.watchdog.feature.auth.authSky
import com.shahaabapps.watchdog.feature.auth.rememberSky
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// The two-step pages in Settings: the blue sky with its picture, and the sheet that rides up over its bottom edge.

/** The sky under the status bar while the keyboard is up. */
private val SKY_TYPING = 88.dp
private val SHEET = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

/**
 * One two-step page: [sky] is the picture on the blue, [sheet] the words and buttons under it.
 * The sky folds away while the keyboard is up, so the field and its button stay in view; [typingSky]
 * is what stays on the strip that is left, and [over] is drawn over the whole page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MfaStage(
    skyHeight: Dp,
    onBack: () -> Unit,
    centered: Boolean = false,
    typingSky: (@Composable BoxScope.() -> Unit)? = null,
    over: (@Composable BoxScope.() -> Unit)? = null,
    sky: @Composable BoxScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    NavyStatusBar()
    val typing = WindowInsets.isImeVisible
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The sky goes on from where the page before left it, as at sign-in.
    val tall by rememberSky(if (typing) statusBar + SKY_TYPING else skyHeight)
    Box(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).imePadding()) {
        Box(Modifier.fillMaxWidth().height(tall).authSky(AppTheme.colors.dark)) {
            if (!typing) sky() else typingSky?.invoke(this)
            OkSkyBack(onBack, Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp))
        }
        // The parts of the sheet rise in one after another when the page opens.
        RisingPage(page = Unit) {
            Column(
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(13.dp),
                modifier = Modifier
                    .padding(top = (tall - SHEET_OVERLAP).coerceAtLeast(0.dp))
                    .fillMaxSize()
                    .clip(SHEET)
                    .background(AppTheme.colors.groupedBackground)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 26.dp),
                content = sheet,
            )
        }
        over?.invoke(this)
    }
}

/** The same mark, small, for the strip of sky left while the keyboard is up. */
@Composable
internal fun BoxScope.TypingMarkArt(eyesClosed: Boolean, mood: MarkMood? = null) {
    TypingMark(eyesClosed = eyesClosed, sheetOverlap = SHEET_OVERLAP, mood = mood)
}

/**
 * "Password" and "Code": the first key in its place, the second place still empty, and the mark between
 * them. With [key] the empty place says where it is, lights up as the key comes near and takes it; the
 * mark hops as it does.
 */
@Composable
internal fun BoxScope.TwoKeysArt(key: SecondKey? = null) {
    val reach = with(LocalDensity.current) { KEY_NEAR.toPx() }
    val mood = remember { MarkMood() }
    val placed = key?.placed == true
    LaunchedEffect(placed) { if (placed) mood.poke() }
    // The picture keeps its left-to-right order in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp)) {
            // On a narrow phone the places give way to the mark between them.
            val slot = ((maxWidth - TWO_KEYS_MARK) / 2 + SLOT_TUCKS).coerceIn(SLOT_LEAST, SLOT_MOST)
            BrandMark(
                size = TWO_KEYS_MARK,
                modifier = Modifier.align(Alignment.BottomCenter).offset(x = (-5).dp).padding(bottom = 44.dp),
                mood = mood,
            )
            KeySlot(
                OkIcons.Lock,
                str(R.string.p_password),
                filled = true,
                size = slot,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 58.dp),
            )
            KeySlot(
                OkIcons.Key,
                str(R.string.py_code),
                filled = placed,
                size = slot,
                hot = key != null && key.held && key.near(reach),
                onPlace = { key?.slot = it },
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 58.dp),
            )
        }
    }
}

private val TWO_KEYS_MARK = 126.dp

/** A place for a key is this big, smaller on a narrow phone, where the mark's box may also lie under its edge by this much. */
private val SLOT_MOST = 104.dp
private val SLOT_LEAST = 72.dp
private val SLOT_TUCKS = 8.dp

/** A place for a key: a dashed square. The one that has its key is solid; a key that has just gone in pops, with a small puff. */
@Composable
private fun KeySlot(
    icon: ImageVector,
    label: String,
    filled: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    hot: Boolean = false,
    onPlace: ((Offset) -> Unit)? = null,
) {
    val still = rememberReducedMotion()
    val lit by animateFloatAsState(if (hot) 1f else 0f, label = "slotHot")
    // The place still waiting for its key breathes, to say "this one is next".
    val breath = if (!filled && !still) {
        rememberInfiniteTransition(label = "slot").animateFloat(
            1f,
            SLOT_PULSE_TO,
            infiniteRepeatable(tween(SLOT_PULSE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "slotPulse",
        )
    } else {
        null
    }
    // Only a key that goes in while the page is up pops; the first one was there from the start.
    val pop = remember { Animatable(1f) }
    val puff = remember { Animatable(1f) }
    val before = remember { booleanArrayOf(filled) }
    LaunchedEffect(filled) {
        val wentIn = filled && !before[0]
        before[0] = filled
        if (!wentIn || still) return@LaunchedEffect
        launch {
            puff.snapTo(0f)
            puff.animateTo(1f, tween(PUFF_MS, easing = LinearOutSlowInEasing))
        }
        pop.snapTo(KEY_POP_FROM)
        pop.animateTo(1f, tween(KEY_POP_MS, easing = KEY_POP))
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .onGloballyPositioned { onPlace?.invoke(it.centreInWindow()) }
                .size(size)
                .graphicsLayer {
                    val grown = (breath?.value ?: 1f) + (SLOT_HOT_SCALE - 1f) * lit
                    scaleX = grown
                    scaleY = grown
                }
                .drawBehind { keySlot(lit) },
        ) {
            val tint = Color.White.copy(alpha = if (filled) 1f else SLOT_EMPTY)
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(40.dp)
                    .drawBehind { keyPuff(puff.value) }
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    },
            )
        }
        Text(label, color = Color.White, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** The dashed square itself; it fills with white as it is [lit]. */
private fun DrawScope.keySlot(lit: Float) {
    val corner = CornerRadius(size.width * SLOT_ROUND)
    drawRoundRect(Color.White.copy(alpha = SLOT_FILL), cornerRadius = corner)
    if (lit > 0f) drawRoundRect(Color.White.copy(alpha = lit), cornerRadius = corner)
    val dash = SLOT_DASH.toPx()
    drawRoundRect(
        Color.White,
        cornerRadius = corner,
        style = Stroke(width = SLOT_LINE.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
    )
}

/** A few dots leaving the middle as a key goes in, [k] of the way out; nothing at rest. */
private fun DrawScope.keyPuff(k: Float) {
    if (k >= 1f) return
    repeat(PUFF_DOTS) { i ->
        val turn = i * 2f * PI.toFloat() / PUFF_DOTS
        val out = PUFF_REACH.toPx() * k * if (i % 2 == 0) 1f else PUFF_SHORT
        val at = Offset(center.x + cos(turn) * out, center.y + sin(turn) * out)
        drawCircle(PUFF_COLORS[i % PUFF_COLORS.size].copy(alpha = 1f - k), radius = PUFF_DOT.toPx() * (1f - k / 2f), center = at)
    }
}

private const val SLOT_PULSE_TO = 1.07f
private const val SLOT_PULSE_MS = 1000
private const val SLOT_FILL = 0.16f
private const val SLOT_EMPTY = 0.55f

/** The square's corners, as a part of its side, and its dashed line. */
private const val SLOT_ROUND = 0.32f
private val SLOT_LINE = 3.6.dp
private val SLOT_DASH = 8.4.dp

/** The empty place as the key comes within reach: white, and this much bigger. */
private const val SLOT_HOT_SCALE = 1.18f

private const val KEY_POP_MS = 450
private const val KEY_POP_FROM = 0.6f
private val KEY_POP = CubicBezierEasing(0.3f, 2f, 0.45f, 1f)

private const val PUFF_MS = 600
private const val PUFF_DOTS = 10
private const val PUFF_SHORT = 0.65f
private val PUFF_REACH = 46.dp
private val PUFF_DOT = 3.5.dp
private val PUFF_COLORS = listOf(Color(0xFFFFC23D), Color.White, Color(0xFF7BE3C4))

/** An envelope with an amber seal, for "Verify your email first": it flies in and its flap closes, as on "Check your inbox". */
@Composable
internal fun BoxScope.EnvelopeArt(again: Boolean = false) {
    Envelope(again = again)
}

private val GOOD = Color(0xFF137A56)

/** How many backup codes a full set has: one white mark around the smile for each. */
internal const val CODES_IN_A_SET = 10
private const val FULL_TURN = 360f
private const val SPENT_ALPHA = 0.26f
private const val SPENT_SCALE = 0.74f

/**
 * How the ring of codes turns: slowly for as long as it is seen, faster after a push, which dies away.
 * While it is pushed it also swells a little.
 */
@Stable
internal class RingSpin {
    /** How far round it is, in degrees. */
    var turned by mutableFloatStateOf(0f)
        private set

    /** How much bigger than at rest the ring is: 1 at rest. */
    var swell by mutableFloatStateOf(1f)
        private set

    /** Seconds since it was first seen, for the marks' own small breathing. */
    var seconds by mutableFloatStateOf(0f)
        private set

    private var push = 0f

    /** Turns it on by [speed] degrees a second. */
    fun push(speed: Float = PUSH_TAP) {
        push += speed
    }

    /** From the top again, for the codes that have just landed on it. */
    fun start() {
        turned = 0f
        push = PUSH_LANDED
    }

    fun step(dt: Float) {
        seconds += dt
        turned = (turned + (RING_SLOW + push) * dt) % FULL_TURN
        push *= exp(-PUSH_DIES * dt)
        val to = 1f + (push / PUSH_TAP * SWELL_A_TAP).coerceAtMost(SWELL_MOST)
        swell += (to - swell) * (dt * SWELL_QUICK).coerceAtMost(1f)
    }
}

/** 0.16 radians a second at rest; a tap adds 7, landed codes 5, and a push dies away by exp(-1.9 t). */
private const val RING_SLOW = 9.17f
private const val PUSH_TAP = 401f
private const val PUSH_LANDED = 286f
private const val PUSH_DIES = 1.9f
private const val SWELL_A_TAP = 0.21f
private const val SWELL_MOST = 0.16f
private const val SWELL_QUICK = 10f
private const val NANOS = 1_000_000_000f
private const val LONGEST_FRAME_S = 0.05f

/**
 * Two-step sign-in is on: the mark with a green tick, and around it one white mark for each
 * backup code of the set; the ones already used are pale. Nothing is drawn around it until the
 * count has loaded, nor while the codes are still on their way to it ([landing]).
 */
@Composable
internal fun BoxScope.CodesRingArt(remaining: Int?, spin: RingSpin = remember { RingSpin() }, landing: Boolean = false) {
    val still = rememberReducedMotion()
    val turning = remaining != null && !landing && !still
    LaunchedEffect(turning) {
        var last = 0L
        while (turning) {
            withFrameNanos { now ->
                if (last != 0L) spin.step(((now - last) / NANOS).coerceAtMost(LONGEST_FRAME_S))
                last = now
            }
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .align(Alignment.Center)
            .offset(y = -RING_UP)
            .size(RING_BOX)
            // A tap gives the ring a push: it spins on and slows down.
            .pointerInput(turning) { detectTapGestures { if (turning) spin.push() } },
    ) {
        if (remaining != null && !landing) Canvas(Modifier.fillMaxSize()) { codesRing(remaining, spin) }
        BrandMark(size = 88.dp)
        // No codes left: the tick gives way to a "!".
        val none = remaining == 0
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = 30.dp, y = 24.dp)
                .size(27.dp)
                .clip(CircleShape)
                .background(Color.White)
                .padding(2.5.dp)
                .clip(CircleShape)
                .background(GOOD),
        ) {
            if (none) {
                Text("!", color = Color.White, fontSize = 15.sp, lineHeight = 15.sp, fontWeight = FontWeight.ExtraBold)
            } else {
                Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** The ten marks as [spin] has them, the first [remaining] of them white. */
private fun DrawScope.codesRing(remaining: Int, spin: RingSpin) {
    repeat(CODES_IN_A_SET) { i ->
        val on = i < remaining
        val wide = CODE_MARK_WIDE.toPx() * if (on) 1f else SPENT_SCALE
        val tall = CODE_MARK_TALL.toPx() * if (on) 1f else SPENT_SCALE
        val breath = if (on && spin.seconds > 0f) RING_BREATH.toPx() * sin(spin.seconds * RING_BREATH_FAST + i) else 0f
        val reach = RING_REACH.toPx() * spin.swell + breath
        rotate(i * FULL_TURN / CODES_IN_A_SET + spin.turned, center) {
            drawRoundRect(
                Color.White.copy(alpha = if (on) 1f else SPENT_ALPHA),
                topLeft = Offset(center.x - wide / 2f, center.y - reach - tall / 2f),
                size = Size(wide, tall),
                cornerRadius = CornerRadius(CODE_MARK_ROUND.toPx() * wide / CODE_MARK_WIDE.toPx()),
            )
        }
    }
}

private val RING_BOX = 240.dp

/** The ring's middle is this much above the middle of the sky; its marks stand this far from it. */
internal val RING_UP = 4.dp
internal val RING_REACH = 86.dp
private val RING_BREATH = 2.4.dp
private const val RING_BREATH_FAST = 1.7f

/** One mark of the ring. */
internal val CODE_MARK_WIDE = 20.dp
internal val CODE_MARK_TALL = 32.dp
internal val CODE_MARK_ROUND = 9.dp

/** How many steps turning two-step sign-in on has: connect, code, save. */
private const val WIRE_STEPS = 3
private const val WIRE_WIDE = 390f
private val WIRE_MARK_TOP = 6.dp

/**
 * The three steps on the sky: a white line that dips where the parent is, the mark sitting on it there,
 * and the steps' names under it. [step] counts from 0; the ones before it show a tick.
 */
@Composable
internal fun BoxScope.MfaWire(step: Int) {
    val names = listOf(str(R.string.py_step_connect), str(R.string.py_code), str(R.string.py_step_save))
    BoxWithConstraints(Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp).fillMaxWidth().height(150.dp)) {
        val wide = maxWidth
        // The prototype puts the steps at 68, 195 and 322 of 390.
        val at = listOf(68f / WIRE_WIDE, 195f / WIRE_WIDE, 322f / WIRE_WIDE)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val here = at[if (rtl) WIRE_STEPS - 1 - step else step]
        val markX by animateDpAsState(wide * here - 56.dp, label = "mfaWireMark")
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / WIRE_WIDE
            val x = here * WIRE_WIDE
            val line = Path().apply {
                moveTo(-6f * k, 104f * k)
                quadraticTo(x / 2f * k, 122f * k, x * k, 122f * k)
                quadraticTo((x + 396f) / 2f * k, 122f * k, 396f * k, 104f * k)
            }
            drawPath(line, Color.White.copy(alpha = 0.95f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxSize()) {
                BrandMark(size = 112.dp, modifier = Modifier.offset { IntOffset(markX.roundToPx(), WIRE_MARK_TOP.roundToPx()) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 127.dp)) {
            names.forEachIndexed { i, name ->
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val fill = when {
                        i < step -> Color.White
                        i == step -> WIRE_NOW
                        else -> Color.White.copy(alpha = 0.28f)
                    }
                    Box(Modifier.size(22.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                        if (i < step) {
                            Icon(OkIcons.Check, contentDescription = null, tint = WIRE_TICK, modifier = Modifier.size(13.dp))
                        } else {
                            Text(
                                "${i + 1}",
                                color = if (i == step) WIRE_INK else Color.White,
                                fontSize = 13.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

private val WIRE_NOW = Color(0xFFFFC23D)
private val WIRE_TICK = Color(0xFF1B5BE0)
private val WIRE_INK = Color(0xFF14213D)
