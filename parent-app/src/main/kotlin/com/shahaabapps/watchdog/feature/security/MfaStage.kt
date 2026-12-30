package com.shahaabapps.watchdog.feature.security

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.shahaabapps.watchdog.feature.auth.TypingMark
import com.shahaabapps.watchdog.feature.auth.authSky
import kotlinx.coroutines.launch

// The two-step pages in Settings: the blue sky with its picture, and the sheet that rides up over its bottom edge.

/** How far the sheet rides up over the sky, and how tall the sky is while the keyboard is up. */
private val SHEET_OVERLAP = 24.dp
private val SKY_TYPING = 96.dp

/** The sky under the status bar while the keyboard is up, on a page that keeps the small mark there. */
private val SKY_TYPING_MARK = 88.dp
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
    val typing = WindowInsets.isImeVisible
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val folded = if (typingSky != null) statusBar + SKY_TYPING_MARK else SKY_TYPING
    val tall by animateDpAsState(if (typing) folded else skyHeight, label = "mfaSky")
    Box(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).imePadding()) {
        Box(Modifier.fillMaxWidth().height(tall).authSky(AppTheme.colors.dark)) {
            if (!typing) sky() else typingSky?.invoke(this)
            OkSkyBack(onBack, Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp))
        }
        // The parts of the sheet rise in one after another when the page opens.
        RisingPage(page = Unit) {
            Column(
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .padding(top = tall - SHEET_OVERLAP)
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

/** The mark alone on the sky, clear of the sheet's top edge. Its eyes shut while a hidden password is typed. */
@Composable
internal fun BoxScope.MarkArt(eyesClosed: Boolean = false, mood: MarkMood? = null) {
    BrandMark(
        size = 112.dp,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
        eyesClosed = eyesClosed,
        mood = mood,
    )
}

/** The same mark, small, for the strip of sky left while the keyboard is up. */
@Composable
internal fun BoxScope.TypingMarkArt(eyesClosed: Boolean, mood: MarkMood? = null) {
    TypingMark(eyesClosed = eyesClosed, sheetOverlap = SHEET_OVERLAP, mood = mood)
}

/**
 * "Password" and "Code": the first key in its place, the second place still empty, and the mark between
 * them. With [key] the empty place says where it is, lights up as the key comes near and takes it.
 */
@Composable
internal fun BoxScope.TwoKeysArt(key: SecondKey? = null) {
    val reach = with(LocalDensity.current) { SLOT_NEAR.toPx() }
    // The picture keeps its left-to-right order in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 42.dp),
        ) {
            KeySlot(OkIcons.Lock, str(R.string.p_password), filled = true)
            BrandMark(size = 96.dp, modifier = Modifier.offset(y = 10.dp))
            KeySlot(
                OkIcons.Key,
                str(R.string.py_code),
                filled = key?.placed == true,
                hot = key != null && key.held && key.near(reach),
                modifier = Modifier.onGloballyPositioned { key?.slot = it.centreInWindow() },
            )
        }
    }
}

/** A place for a key: a dashed square. The one that has its key is brighter. */
@Composable
private fun KeySlot(icon: ImageVector, label: String, filled: Boolean, modifier: Modifier = Modifier, hot: Boolean = false) {
    val lit by animateFloatAsState(if (hot) 1f else 0f, label = "slotHot")
    // The place still waiting for its key breathes, to say "this one is next".
    val breath = if (!filled && !rememberReducedMotion()) {
        rememberInfiniteTransition(label = "slot").animateFloat(
            1f,
            SLOT_PULSE_TO,
            infiniteRepeatable(tween(SLOT_PULSE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "slotPulse",
        )
    } else {
        null
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(84.dp)
                .graphicsLayer {
                    val size = (breath?.value ?: 1f) + (SLOT_HOT_SCALE - 1f) * lit
                    scaleX = size
                    scaleY = size
                }
                .drawBehind {
                    val corner = CornerRadius(24.dp.toPx())
                    if (filled) drawRoundRect(Color.White.copy(alpha = SLOT_FILL), cornerRadius = corner)
                    if (lit > 0f) drawRoundRect(Color.White.copy(alpha = lit), cornerRadius = corner)
                    drawRoundRect(
                        Color.White.copy(alpha = SLOT_EDGE),
                        cornerRadius = corner,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 7.dp.toPx())),
                        ),
                    )
                },
        ) {
            val tint = Color.White.copy(alpha = if (filled) 1f else SLOT_EMPTY)
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(34.dp))
        }
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

private const val SLOT_PULSE_TO = 1.07f
private const val SLOT_PULSE_MS = 1000
private const val SLOT_FILL = 0.18f
private const val SLOT_EDGE = 0.95f
private const val SLOT_EMPTY = 0.55f

/** The empty place as the key comes within reach: white, and this much bigger. */
private const val SLOT_HOT_SCALE = 1.18f
private val SLOT_NEAR = 74.dp

/** An envelope with an amber seal, for "Verify your email first": it flies in and its flap closes. */
@Composable
internal fun BoxScope.EnvelopeArt(again: Boolean = false) {
    Envelope(again = again, wide = 150.dp, up = 46.dp)
}

private val GOOD = Color(0xFF19A373)

/** How many backup codes a full set has: one white mark around the smile for each. */
private const val CODES_IN_A_SET = 10
private const val FULL_TURN = 360f
/** One slow turn of the ring. */
private const val RING_TURN_MS = 48_000
private const val SPENT_ALPHA = 0.26f
private const val SPENT_SCALE = 0.74f

/**
 * Two-step sign-in is on: the mark with a green tick, and around it one white mark for each
 * backup code of the set; the ones already used are pale. Nothing is drawn around it until the
 * count has loaded.
 */
@Composable
internal fun BoxScope.CodesRingArt(remaining: Int?) {
    val still = rememberReducedMotion()
    // A tap gives the ring a push: it spins on and slows down.
    val push = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 34.dp)
            .size(RING_BOX)
            .pointerInput(still) {
                detectTapGestures {
                    if (!still) scope.launch { push.animateTo(push.value + PUSH_TURN, tween(PUSH_MS, easing = LinearOutSlowInEasing)) }
                }
            },
    ) {
        // The ring of codes turns slowly around the mark.
        val turn = if (rememberReducedMotion()) {
            null
        } else {
            rememberInfiniteTransition(label = "ring").animateFloat(
                0f,
                FULL_TURN,
                infiniteRepeatable(tween(RING_TURN_MS, easing = LinearEasing)),
                label = "ringTurn",
            )
        }
        if (remaining != null) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = (turn?.value ?: 0f) + push.value }) {
                val reach = RING_REACH.toPx()
                repeat(CODES_IN_A_SET) { i ->
                    val on = i < remaining
                    val wide = MARK_WIDE.toPx() * if (on) 1f else SPENT_SCALE
                    val tall = MARK_TALL.toPx() * if (on) 1f else SPENT_SCALE
                    rotate(i * FULL_TURN / CODES_IN_A_SET, center) {
                        drawRoundRect(
                            Color.White.copy(alpha = if (on) 1f else SPENT_ALPHA),
                            topLeft = Offset(center.x - wide / 2f, center.y - reach - tall / 2f),
                            size = Size(wide, tall),
                            cornerRadius = CornerRadius(wide / 2f),
                        )
                    }
                }
            }
        }
        BrandMark(size = 72.dp)
        // No codes left: the tick gives way to a red "!".
        val none = remaining == 0
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 26.dp, y = 22.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White)
                .padding(2.dp)
                .clip(CircleShape)
                .background(if (none) NONE_LEFT else GOOD),
        ) {
            if (none) {
                Text("!", color = Color.White, fontSize = 15.sp, lineHeight = 15.sp, fontWeight = FontWeight.ExtraBold)
            } else {
                Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

private val NONE_LEFT = Color(0xFFE0463A)

/** A push turns the ring this much further, slowing all the way. */
private const val PUSH_TURN = 211f
private const val PUSH_MS = 2000
private val RING_BOX = 212.dp
private val RING_REACH = 86.dp
private val MARK_WIDE = 14.dp
private val MARK_TALL = 26.dp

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
    BoxWithConstraints(Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp).fillMaxWidth().height(150.dp)) {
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
