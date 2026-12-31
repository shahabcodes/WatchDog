package com.shahaabapps.watchdog.feature.security

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.shahaabapps.core.ui.components.CODE_RING_ACCEPT_MS
import com.shahaabapps.core.ui.components.CODE_RING_WELCOME_MS
import com.shahaabapps.core.ui.components.CodeRingClock
import com.shahaabapps.core.ui.components.CodeRingPhase
import com.shahaabapps.core.ui.components.CodeRingState
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.components.PopEasing
import com.shahaabapps.core.ui.components.RisingLetters
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.breathingEdge
import com.shahaabapps.core.ui.components.codeRingTile
import com.shahaabapps.core.ui.components.drawCodePetal
import com.shahaabapps.core.ui.components.goodTurn
import com.shahaabapps.core.ui.components.lingering
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.components.shakeWhen
import com.shahaabapps.core.ui.components.waitingBreath
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.BrandMark
import com.shahaabapps.watchdog.feature.auth.KeysStage
import com.shahaabapps.watchdog.feature.auth.MarkMood
import com.shahaabapps.watchdog.feature.auth.SHEET_OVERLAP
import com.shahaabapps.watchdog.feature.auth.TOTP_CODE_LENGTH
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// The six-number page of two-step sign-in inside Settings: the same look as the one at sign-in
// (feature/auth/AuthMfaStep.kt), over this screen's own view model.

/** An authenticator shows a new code this often. */
private const val TOTP_PERIOD_SECONDS = 30L
private const val MILLIS_PER_SECOND = 1000L
private const val FULL_TURN = 360f
private const val QUARTER_TURN_BACK = -90f

/** Seconds until the authenticator app moves on to its next code. */
private fun secondsToNextCode(): Int =
    (TOTP_PERIOD_SECONDS - (System.currentTimeMillis() / MILLIS_PER_SECOND) % TOTP_PERIOD_SECONDS).toInt()

/** What is on the clipboard, as text; empty when there is nothing to paste. */
private fun clipboardText(context: Context): String {
    val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip
    return clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
}

/** What the six-number page shows, and what it is typing into. */
internal class CodePageState(
    val title: String,
    val line: String,
    val error: String?,
    val code: String,
    val busy: Boolean,
    /** The code was right: the tiles spiral into the mark. */
    val good: Boolean = false,
    /** What the page says once a right code is on its way in: what it did. Null to go on saying it is checking. */
    val doneTitle: String? = null,
    val doneLine: String? = null,
) {
    /**
     * This page as it is drawn for the moment after its code was taken: its tiles going in, with nothing
     * to press, and [doneTitle] over [doneLine] to say what the code did.
     */
    fun accepted(doneTitle: String? = null, doneLine: String? = null) =
        CodePageState(title, line, error = null, code = code, busy = true, good = true, doneTitle = doneTitle, doneLine = doneLine)
}

/** The six-number page as it was last drawn, kept by the screen it belongs to. */
internal class CodePageMemory {
    var last: CodePageState? = null

    /** Where the page's tiles are while its code is checked, so the page drawn after a right code goes on from there. */
    val ring = CodeRingState()
}

/**
 * The six-number page for the moment after its code was taken, so its petals are seen circling the mark
 * and spiral into it before the screen moves on; null at any other time. It stays until they are in and
 * a moment more, by the ring's own word. [showing] is whether the screen is on that page now, and
 * [accepted] whether, having left it, it left because the code was right. [doneTitle] and [doneLine] are
 * what that page then says the code did.
 */
@Composable
internal fun codeFarewell(
    memory: CodePageMemory,
    showing: Boolean,
    accepted: Boolean,
    doneTitle: String? = null,
    doneLine: String? = null,
): CodePageState? {
    val was = lingering(showing, CODE_RING_ACCEPT_MS, done = { memory.ring.closed }, restMs = CODE_RING_WELCOME_MS) { from, to ->
        val last = memory.last
        from && !to && accepted && last != null && last.busy && last.code.length == TOTP_CODE_LENGTH
    }
    return if (was && !showing) memory.last?.accepted(doneTitle, doneLine) else null
}

/** The page drawn by [codeFarewell]: the same page, with nothing on it to press, its tiles where [memory] has them. */
@Composable
internal fun CodeFarewellPage(page: CodePageState, memory: CodePageMemory) =
    MfaCodePage(page, onBack = {}, onCode = {}, onComplete = {}, memory = memory)

/**
 * Six numbers from the authenticator app: the tiles on the sky, the number keys on the sheet.
 * [onCode] hears every change; [onComplete] is called once the sixth number is in.
 * [below] is what sits under the keys ("Use a backup code").
 */
@Composable
internal fun MfaCodePage(
    state: CodePageState,
    onBack: () -> Unit,
    onCode: (String) -> Unit,
    onComplete: () -> Unit,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    /** Where the page is kept for [codeFarewell]. */
    memory: CodePageMemory? = null,
) {
    if (memory != null && !state.good) SideEffect { memory.last = state }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val still = rememberReducedMotion()
    val canPaste = remember { hasTextToPaste(context) }
    val ring = memory?.ring ?: remember { CodeRingState() }
    val flights = remember { CodeFlights() }
    val code = state.code
    // What the page says: asking, checking, asking again after a wrong code, or what a right code did.
    val told = state.good && (still || ring.closing)
    val title = when {
        state.error != null -> str(R.string.py_lets_try_again)
        told && state.doneTitle != null -> state.doneTitle
        state.busy -> str(R.string.py_checking_your_code)
        else -> state.title
    }
    val line = state.error ?: when {
        told && state.doneLine != null -> state.doneLine
        state.busy -> str(R.string.py_one_moment)
        else -> state.line
    }
    val type: (String) -> Unit = { typed ->
        val digits = typed.filter(Char::isDigit).take(TOTP_CODE_LENGTH)
        onCode(digits)
        if (digits.length == TOTP_CODE_LENGTH) onComplete()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The keys shrink on a short phone, as in the prototype: between 44 and 58 dp.
        val keyHeight = ((maxHeight - KEYS_FROM) * KEYS_SHARE).coerceIn(44.dp, 58.dp)
        KeysStage(
            Modifier.fillMaxSize(),
            page = AppTheme.colors.groupedBackground,
            above = {
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(start = 22.dp, end = 22.dp, top = 60.dp, bottom = 24.dp + SHEET_OVERLAP),
                ) {
                    RisingPage(page = Unit) {
                        RisingLetters(
                            title,
                            style = OkType.sheetTitle.copy(fontSize = 28.sp, lineHeight = 31.sp),
                            color = Color.White,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    // The line under the title rises in again each time it says something new.
                    RisingPage(page = line) {
                        Text(
                            line,
                            color = if (state.error != null) ERROR_ON_SKY else Color.White.copy(alpha = LINE_ON_SKY),
                            fontSize = 16.5.sp,
                            lineHeight = 22.sp,
                            fontWeight = if (state.error != null) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(top = 4.dp).rise(),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    CodeTiles(
                        code,
                        wrong = state.error != null,
                        good = state.good,
                        checking = state.busy,
                        ring = ring,
                        flights = flights,
                        // A finger rubbed across the tiles takes the numbers off from where it began.
                        onRub = if (state.busy || state.error != null) null else { from -> onCode(code.take(from)) },
                    )
                }
                OkSkyBack(onBack, Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp))
            },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(AppTheme.colors.groupedBackground)
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 16.dp),
            ) {
                NextCodeLine()
                NumberKeys(
                    keyHeight = keyHeight,
                    enabled = !state.busy,
                    // After a wrong code the next number starts a new one.
                    onDigit = {
                        if (code.length < TOTP_CODE_LENGTH) {
                            if (!still) flights.fly(it, code.length)
                            type(code + it)
                        } else if (state.error != null) {
                            type(it)
                        }
                    },
                    offerPaste = code.isEmpty() && !state.busy && canPaste,
                    onPaste = {
                        // A pasted code goes in one number at a time, as if typed.
                        val pasted = clipboardText(context).filter(Char::isDigit).take(TOTP_CODE_LENGTH)
                        scope.launch {
                            for (n in 1..pasted.length) {
                                type(pasted.take(n))
                                if (n < pasted.length && !still) delay(PASTE_STEP_MS)
                            }
                        }
                    },
                    // The row of a wrong code has emptied itself: deleting leaves it empty.
                    onDelete = { onCode(if (state.error != null && code.length == TOTP_CODE_LENGTH) "" else code.dropLast(1)) },
                    flights = flights,
                )
                below?.invoke(this)
            }
        }
        CodeFlightLayer(flights)
    }
}

private val KEYS_FROM = 560.dp
private const val KEYS_SHARE = 0.2f
private val ERROR_ON_SKY = Color(0xFFFFE0DA)
private const val LINE_ON_SKY = 0.92f
private const val TYPED_LIGHTEN = 0.16f
private const val WAITING_TILE = 0.72f
private const val WAITING_EDGE = 0.9f
private const val DASH_ALPHA = 0.28f
private val TILE_INK = Color(0xFF14213D)
private val TILE_EDGE = Color(0xFF2468EE)
private val TILE_WRONG = Color(0xFFE0463A)
private val TILE_GOOD = Color(0xFF137A56)
private val TILE_CORNER = 16.dp

/** How long a wrong code stays, red, before its tiles turn back over: the shake and a moment more. */
private const val WRONG_SHOWS_MS = 650L

/** A wrong code's numbers go one by one, last first, this far apart. */
private const val DROP_STEP_MS = 60L
private const val TILE_COLOUR_MS = 200

/** How much a tile swells as it turns green. */
private const val GOOD_BUMP = 0.07f
private val TILE_GAP = 8.dp
private val TILE_HEIGHT = 64.dp
private val MARK_SIZE = 64.dp

/** The mark's box is a little less tall than wide. */
private const val MARK_TALL = 2.6f / 2.7f

/** The six blues of the tiles, first to last. */
private val TILE_BLUES = listOf(
    Color(0xFF1B5BE0), Color(0xFF2468EE), Color(0xFF2F7BFF), Color(0xFF3F8BFF), Color(0xFF5A9DFF), Color(0xFF6FAEFF),
)

/** How long the whole code is seen in its row before its tiles leave to circle the mark. */
private const val LAST_NUMBER_MS = 420L

/** A tile turns into a petal, and back, in this long. */
private const val PETAL_MS = 420

/** A petal is its tile's blue with this much white in it, and one half of it, down its length, has this much more. */
private const val PETAL_LIGHTEN = 0.2f
private const val PETAL_FACET = 0.16f

/** A tile's number is gone by half of the way to a petal. */
private const val PETAL_NUMBER_LEAVES = 2f

/**
 * How far tile number [index] is turned into a petal, 0 to 1: it turns as it leaves its place for the
 * [ring], and turns back as it comes home. Never under reduced motion, where no tile leaves.
 */
@Composable
private fun petalMorph(ring: CodeRingState, index: Int): State<Float> {
    val petal by remember(ring, index) { derivedStateOf { ring.petal(index) } }
    return animateFloatAsState(if (petal) 1f else 0f, tween(PETAL_MS, easing = FastOutSlowInEasing), label = "codePetal")
}

/**
 * How many numbers of a code are still on their tiles: all of them, until it is [wrong]; then, after
 * a moment to see it, they go one by one from the last. All at once when [still].
 */
@Composable
private fun numbersKept(typed: String, wrong: Boolean, still: Boolean): Int {
    var kept by remember { mutableIntStateOf(TOTP_CODE_LENGTH) }
    LaunchedEffect(wrong, typed) {
        kept = TOTP_CODE_LENGTH
        if (!wrong) return@LaunchedEffect
        delay(WRONG_SHOWS_MS)
        if (still) {
            kept = 0
            return@LaunchedEffect
        }
        for (left in TOTP_CODE_LENGTH - 1 downTo 0) {
            kept = left
            delay(DROP_STEP_MS)
        }
    }
    return if (wrong) kept else TOTP_CODE_LENGTH
}

/**
 * The code so far: a blue tile for each number typed, a white one for the next, pale ones after; the mark
 * sits over the next and hops there. A tile turns over to show its number, and the one that waits
 * for the next breathes. While the code is [checking] the tiles leave their places, turn into petals
 * and circle the mark ([ring]). A [good] code goes on circling until it has been seen, then spirals
 * into the mark; a [wrong] one flies back, tiles again, shakes the row, shows red and then drops its
 * numbers one by one. Under reduced motion the tiles stay where they are, and a good code turns them green.
 */
@Composable
internal fun CodeTiles(
    typed: String,
    wrong: Boolean = false,
    good: Boolean = false,
    checking: Boolean = false,
    ring: CodeRingState = remember { CodeRingState() },
    flights: CodeFlights? = null,
    onRub: ((Int) -> Unit)? = null,
) {
    val full = typed.length == TOTP_CODE_LENGTH
    val still = rememberReducedMotion()
    // The last number is seen on its tile before any tile leaves. Only the flight waits: the code is already sent.
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(full) {
        seen = false
        if (full) {
            delay(LAST_NUMBER_MS)
            seen = true
        }
    }
    val phase = when {
        good -> CodeRingPhase.Accepted
        wrong && full -> CodeRingPhase.Rejected
        checking && full && seen -> CodeRingPhase.Checking
        else -> CodeRingPhase.Idle
    }
    CodeRingClock(ring, phase)
    val flying = ring.flying
    // A wrong code is shown as wrong once its tiles are back in their places.
    val landedWrong = wrong && full && !flying
    val kept = numbersKept(typed, landedWrong, still)
    val code = typed.take(kept)
    // Each number of a wrong code falls out of its tile as the tile turns back over.
    if (flights != null && landedWrong && !still) {
        LaunchedEffect(kept) { typed.getOrNull(kept)?.let { flights.fall(kept, it) } }
    }
    val said = str(R.string.py_code_x_of_6_numbers, code.length)
    // While the tiles are away the mark waits in the middle, for them to circle.
    val centred = !still && (flying || phase == CodeRingPhase.Checking || phase == CodeRingPhase.Accepted)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = said }) {
            val wide = maxWidth
            val tile = (wide - TILE_GAP * (TOTP_CODE_LENGTH - 1)) / TOTP_CODE_LENGTH
            val step = tile + TILE_GAP
            val next = code.length.coerceAtMost(TOTP_CODE_LENGTH - 1)
            val markTall = MARK_SIZE * MARK_TALL
            // The ring's centre is the mark's own, once it is in the middle. In dp, from the corner of this box.
            val centre = Offset(wide.value / 2, markTall.value / 2)
            Column {
                CodeMark(
                    x = if (centred) (wide - MARK_SIZE) / 2 else step * next + (tile - MARK_SIZE) / 2,
                    next = next,
                    ring = ring,
                    // With nothing to fly in, the tick comes as soon as the code is right.
                    ticked = ring.done || (still && good),
                )
                // No clip here or above the row, so a tile can leave it.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
                    modifier = Modifier.shakeWhen(landedWrong).rubs(code, enabled = !flying && !still, flights = flights, onRub = onRub),
                ) {
                    repeat(TOTP_CODE_LENGTH) { i ->
                        val home = Offset((step * i + tile / 2).value, (markTall + TILE_HEIGHT / 2).value)
                        CodeTile(
                            code.getOrNull(i),
                            current = i == code.length,
                            face = if (landedWrong) TILE_WRONG else lerp(TILE_BLUES[i], Color.White, TYPED_LIGHTEN),
                            // The petals stay blue; only tiles that do not fly turn green.
                            turnsGood = goodTurn(good && still, i),
                            petal = petalMorph(ring, i),
                            width = tile,
                            // The tile the mark has just hopped onto gives under it.
                            dips = i == next && !centred,
                            modifier = Modifier
                                .onGloballyPositioned { flights?.tileAt(i, it.centreInWindow()) }
                                .zIndex(if (flying) 1f else 0f)
                                .codeRingTile(ring, i, home, centre),
                        )
                    }
                }
            }
        }
    }
}

/** The mark swells this much as a right code reaches it, on a soft spring; then a small tick pops on it. */
private const val MARK_SWELL = 1.75f
private const val SWELL_BOUNCE = 0.4f
private const val SWELL_STIFF = 230f
private const val TICK_POP_MS = 300
private val TICK_SIZE = 22.dp

/**
 * The mark over the tiles, [x] from the row's start. Each move to another tile ([next]) is a small
 * hop. As a right code reaches it ([ring]) it swells, and once it is [ticked] it shows a tick.
 */
@Composable
private fun CodeMark(x: Dp, next: Int, ring: CodeRingState, ticked: Boolean) {
    val still = rememberReducedMotion()
    val markX by animateDpAsState(x, tween(if (still) 0 else MARK_HOP_MS, easing = FastOutSlowInEasing), label = "mfaCodeMark")
    val hop = remember { Animatable(1f) }
    var sitsOn by remember { mutableIntStateOf(next) }
    LaunchedEffect(next) {
        if (next == sitsOn || still) return@LaunchedEffect
        sitsOn = next
        hop.snapTo(0f)
        hop.animateTo(1f, tween(MARK_HOP_MS, easing = LinearEasing))
    }
    // A tap on it makes it hop where it stands.
    val mood = remember { MarkMood() }
    val joined = ring.joined
    val swell = remember { Animatable(1f) }
    LaunchedEffect(joined) { swell.animateTo(if (joined) MARK_SWELL else 1f, spring(SWELL_BOUNCE, SWELL_STIFF)) }
    Box(
        Modifier
            .offset { IntOffset(markX.roundToPx(), 0) }
            .graphicsLayer {
                scaleX = swell.value
                scaleY = swell.value
            },
    ) {
        BrandMark(
            size = MARK_SIZE,
            modifier = Modifier.graphicsLayer {
                translationY = -MARK_HOP_HIGH.toPx() * sin(PI * hop.value).toFloat()
                // It squashes a little as it lands.
                val landing = ((hop.value - LANDING_FROM) / (1f - LANDING_FROM)).coerceIn(0f, 1f)
                scaleY = 1f - LANDING_SQUASH * sin(PI * landing).toFloat()
                transformOrigin = TransformOrigin(HALF, 1f)
            },
            mood = mood,
        )
        GoodTick(shown = ticked, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

/** The small green disc with a tick that pops on the mark when the code was right. It says nothing: the page does. */
@Composable
private fun GoodTick(shown: Boolean, modifier: Modifier = Modifier) {
    val pop by animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) TICK_POP_MS else 0, easing = PopEasing), label = "codeTick")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TICK_SIZE)
            .graphicsLayer {
                scaleX = pop
                scaleY = pop
                alpha = pop.coerceIn(0f, 1f)
            }
            .clip(CircleShape)
            .background(TILE_GOOD)
            .border(BorderStroke(2.dp, Color.White), CircleShape),
    ) {
        Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}

private const val MARK_HOP_MS = 270
private val MARK_HOP_HIGH = 34.dp
private const val LANDING_FROM = 0.75f
private const val LANDING_SQUASH = 0.14f
private const val HALF = 0.5f

/** A tile turning over: how long, how long it waits, and how far back the eye sits. */
private const val FLIP_MS = 460
private const val FLIP_WAIT_MS = 130
private const val HALF_TURN = 180f
private const val FLIP_DEPTH = 14f
private val FLIP_EASING = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

/**
 * One tile of the code: empty, waiting ([current]) or turned over to its [digit] on [face]. As it
 * becomes a [petal] (0 to 1) its number fades and its face is cut to the petal, lighter down one half.
 */
@Composable
private fun CodeTile(
    digit: Char?,
    current: Boolean,
    face: Color,
    turnsGood: State<Float>,
    petal: State<Float>,
    width: Dp,
    modifier: Modifier = Modifier,
    dips: Boolean = false,
) {
    val shape = RoundedCornerShape(TILE_CORNER)
    val still = rememberReducedMotion()
    val dip = tileDip(dips, still)
    // 0 = the empty face, 1 = turned over to the number. The number stays on its face while it turns back.
    val turned by animateFloatAsState(
        if (digit != null) 1f else 0f,
        tween(if (still) 0 else FLIP_MS, if (still || digit == null) 0 else FLIP_WAIT_MS, FLIP_EASING),
        label = "codeTile",
    )
    var shown by remember { mutableStateOf(digit) }
    if (digit != null) shown = digit
    val back = turned > HALF
    val typedFace by animateColorAsState(face, tween(if (still) 0 else TILE_COLOUR_MS), label = "codeTileFace")
    val breath = waitingBreath(current && !back)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(width)
            .height(TILE_HEIGHT)
            .graphicsLayer {
                translationY = dip.value * density
                // Past half-way the back face is drawn, turned the rest of the way so it reads upright.
                rotationX = (if (back) turned - 1f else turned) * HALF_TURN
                cameraDistance = FLIP_DEPTH * density
                // Turning green, it swells a little and settles.
                val swell = 1f + GOOD_BUMP * sin(PI * turnsGood.value.coerceIn(0f, 1f)).toFloat()
                scaleX = swell
                scaleY = swell
            }
            .then(
                when {
                    // Drawn, not clipped: the face is the tile's round box, or what of it the petal leaves.
                    back -> Modifier.drawBehind {
                        val morph = petal.value.coerceIn(0f, 1f)
                        val tile = lerp(typedFace, TILE_GOOD, turnsGood.value.coerceIn(0f, 1f))
                        val blue = lerp(tile, lerp(typedFace, Color.White, PETAL_LIGHTEN - TYPED_LIGHTEN), morph)
                        drawCodePetal(morph, TILE_CORNER.toPx(), blue, lerp(blue, Color.White, PETAL_FACET))
                    }
                    current -> Modifier.clip(shape).background(Color.White).breathingEdge(breath, TILE_EDGE, 3.dp, TILE_CORNER)
                    else -> Modifier
                        .clip(shape)
                        .background(Color.White.copy(alpha = WAITING_TILE))
                        .border(BorderStroke(2.dp, Color.White.copy(alpha = WAITING_EDGE)), shape)
                },
            ),
    ) {
        if (back) {
            Text(
                shown?.toString().orEmpty(),
                color = Color.White,
                fontSize = 31.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer { alpha = 1f - (petal.value * PETAL_NUMBER_LEAVES).coerceIn(0f, 1f) },
            )
        } else {
            // The dash is the caret of the tile that waits: it comes and goes with the edge.
            Box(
                Modifier
                    .size(width = 16.dp, height = 4.dp)
                    .graphicsLayer { alpha = if (current) DASH_REST + (1f - DASH_REST) * breath.value else 1f }
                    .clip(RoundedCornerShape(2.dp))
                    .background(TILE_INK.copy(alpha = if (current) DASH_CARET else DASH_ALPHA)),
            )
        }
    }
}

/**
 * How far down a tile is pushed, in dp, by the mark landing on it: once the hop that brought the mark
 * here is over it goes down 8, comes back a little past its place and settles. Not for the tile the
 * mark stands on when the page opens.
 */
@Composable
private fun tileDip(dips: Boolean, still: Boolean): State<Float> {
    val dip = remember { Animatable(0f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(dips) {
        val opening = first[0]
        first[0] = false
        if (!dips || opening || still) return@LaunchedEffect
        delay(MARK_HOP_MS.toLong())
        dip.snapTo(0f)
        dip.animateTo(
            0f,
            keyframes {
                durationMillis = DIP_MS
                DIP_DOWN at DIP_DOWN_AT_MS
                DIP_BACK at DIP_BACK_AT_MS
            },
        )
    }
    return dip.asState()
}

private const val DIP_MS = 330
private const val DIP_DOWN = 8f
private const val DIP_DOWN_AT_MS = 100
private const val DIP_BACK = -2f
private const val DIP_BACK_AT_MS = 230

/** A finger has to travel this far across the tiles before it rubs their numbers off. */
private val RUB_FAR = 18.dp

/**
 * A finger rubbed sideways across the tiles takes the numbers off, from the tile it began on to the
 * last: they are tossed the way the finger went, and [onRub] hears the first tile that is now empty.
 */
private fun Modifier.rubs(code: String, enabled: Boolean, flights: CodeFlights?, onRub: ((Int) -> Unit)?): Modifier {
    if (onRub == null || !enabled || code.isEmpty()) return this
    return pointerInput(code, onRub) {
        var from = -1
        var gone = 0f
        detectHorizontalDragGestures(
            onDragStart = { at ->
                from = (at.x / size.width * TOTP_CODE_LENGTH).toInt()
                gone = 0f
            },
        ) { _, moved ->
            gone += moved
            if (from in code.indices && abs(gone) > RUB_FAR.toPx()) {
                flights?.toss(from, code.drop(from), if (gone < 0f) -1f else 1f)
                onRub(from)
                from = -1
            }
        }
    }
}

/** The dash of the waiting tile: how dark at its darkest, and how much of that is left at its faintest. */
private const val DASH_CARET = 0.6f
private const val DASH_REST = 0.35f

/** How often the ring is drawn again as it empties. */
private const val RING_TICK_MS = 100L
private val RING_ORANGE = Color(0xFFFF9A2E)
private val RING_STROKE = 3.3.dp

/** How much of the authenticator's half minute is left, 1 to 0. */
private fun shareToNextCode(): Float {
    val period = TOTP_PERIOD_SECONDS * MILLIS_PER_SECOND
    return 1f - (System.currentTimeMillis() % period).toFloat() / period
}

/**
 * "A new code comes in 9 s", with a small orange ring that empties as the time runs out, over the
 * authenticator's half minute. The words change once a second; the ring runs smoothly between.
 */
@Composable
internal fun NextCodeLine(track: Color = AppTheme.colors.strongLine, words: Color = AppTheme.colors.secondaryLabel) {
    var left by remember { mutableIntStateOf(secondsToNextCode()) }
    val share = remember { mutableFloatStateOf(shareToNextCode()) }
    val still = rememberReducedMotion()
    LaunchedEffect(still) {
        while (true) {
            left = secondsToNextCode()
            share.floatValue = shareToNextCode()
            delay(if (still) MILLIS_PER_SECOND else RING_TICK_MS)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Canvas(Modifier.size(20.dp)) {
            val stroke = Stroke(width = RING_STROKE.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2f
            val box = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(track, 0f, FULL_TURN, useCenter = false, topLeft = Offset(inset, inset), size = box, style = stroke)
            drawArc(
                RING_ORANGE,
                startAngle = QUARTER_TURN_BACK,
                sweepAngle = FULL_TURN * share.floatValue,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = stroke,
            )
        }
        Text(str(R.string.px_a_new_code_comes_in_x_s, left), color = words, fontSize = 14.5.sp)
    }
}

/**
 * The number keys: 1 to 9, then Paste, 0 and delete. Always left to right. With [flights] each key
 * says where it is, so the number tapped can fly up from it.
 */
@Composable
internal fun NumberKeys(
    keyHeight: Dp,
    enabled: Boolean,
    offerPaste: Boolean,
    onDigit: (String) -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
    colors: KeyColors = plainKeys(),
    ink: Color = MaterialTheme.colorScheme.onBackground,
    flights: CodeFlights? = null,
) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("p", "0", "x"))
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        NumberKey(
                            height = keyHeight,
                            enabled = enabled,
                            onClick = {
                                when (key) {
                                    "p" -> onPaste()
                                    "x" -> onDelete()
                                    else -> onDigit(key)
                                }
                            },
                            modifier = Modifier.weight(1f).onGloballyPositioned { flights?.keyAt(key, it.centreInWindow()) },
                            pulse = key == "p" && offerPaste,
                            colors = colors,
                        ) {
                            when (key) {
                                "p" -> Text(
                                    str(R.string.px_code_paste),
                                    color = if (offerPaste) Color.White else ink,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                "x" -> Icon(
                                    Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = str(R.string.p_delete),
                                    tint = ink,
                                    modifier = Modifier.size(26.dp),
                                )
                                else -> Text(key, color = ink, fontSize = 25.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** How a key goes down under a finger: it sinks onto its ledge and draws in a little. */
private const val KEY_PRESS_MS = 120
private const val KEY_PRESSED_SCALE = 0.96f
private val KEY_LEDGE = 3.dp

/** The Paste key's slow pulse while there is something to paste. */
private const val PULSE_MS = 650
private const val PULSE_TO = 1.06f

/** A key that was tapped keeps its pressed colour for a moment, then fades back. */
private const val KEY_FLASH_MS = 200

/**
 * One key: the card's colour, with a thin edge and a 3 dp ledge under it. Pressed, it sinks onto the
 * ledge and takes the soft colour, which fades away after the tap. With [pulse] it is the main colour
 * and breathes, to say "this one".
 */
@Composable
internal fun NumberKey(
    height: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pulse: Boolean = false,
    colors: KeyColors = plainKeys(),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(17.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val still = rememberReducedMotion()
    val down by animateFloatAsState(if (pressed && enabled && !still) 1f else 0f, tween(KEY_PRESS_MS), label = "keyDown")
    val flash = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val breath = if (pulse && !still) {
        val beat = rememberInfiniteTransition(label = "pastePulse")
        val spec = infiniteRepeatable<Float>(tween(PULSE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse)
        beat.animateFloat(1f, PULSE_TO, spec, label = "paste")
    } else {
        null
    }
    Box(
        modifier = modifier
            .height(height + KEY_LEDGE)
            .graphicsLayer {
                val size = (1f - (1f - KEY_PRESSED_SCALE) * down) * (breath?.value ?: 1f)
                scaleX = size
                scaleY = size
            }
            .clip(shape)
            .background(colors.ledge)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (!still) {
                        scope.launch {
                            flash.snapTo(1f)
                            flash.animateTo(0f, tween(KEY_FLASH_MS))
                        }
                    }
                    onClick()
                },
            )
            .padding(top = KEY_LEDGE * down, bottom = KEY_LEDGE * (1f - down))
            .clip(shape)
            .background(if (pulse) AppTheme.colors.accent else lerp(colors.face, colors.pressed, maxOf(down, flash.value)))
            .border(BorderStroke(1.dp, colors.edge), shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** What a key is drawn in: the ledge under it, its face, its thin edge, and its face while a finger is on it. */
internal class KeyColors(val ledge: Color, val face: Color, val edge: Color, val pressed: Color)

/** Whether there is text waiting to be pasted. Only asks what kind of thing is there, never reads it. */
internal fun hasTextToPaste(context: Context): Boolean {
    val board = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return runCatching {
        board.hasPrimaryClip() && board.primaryClipDescription?.hasMimeType("text/*") == true
    }.getOrDefault(false)
}

/** How long between the numbers of a pasted code as they go in one by one. */
internal const val PASTE_STEP_MS = 95L

/** The keys' colours on a plain page. */
@Composable
private fun plainKeys() = KeyColors(AppTheme.colors.strongLine, AppTheme.colors.card, AppTheme.colors.separator, AppTheme.colors.soft)
