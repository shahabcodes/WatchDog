package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.PopEasing
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import kotlin.math.PI
import kotlin.math.sin

/** How many steps creating an account has: e-mail, password, agree. */
internal const val SIGN_UP_STEPS = 3

/**
 * The three steps on the sky: a white line that dips where the parent is, the
 * mark sitting on it there, and the steps' names under it. Once [lifting] (the account was made)
 * the mark leaves the line and flies off.
 */
@Composable
internal fun StepWire(step: Int, modifier: Modifier = Modifier, lifting: Boolean = false) {
    val names = listOf(str(R.string.p_email), str(R.string.p_password), str(R.string.px_step_agree))
    // The line and the mark keep their left-to-right order; the names follow the language.
    BoxWithConstraints(modifier.fillMaxWidth().height(150.dp)) {
        val wide = maxWidth
        // The prototype puts the steps at 68, 195 and 322 of 390.
        val at = listOf(68f / 390f, 195f / 390f, 322f / 390f)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val still = rememberReducedMotion()
        // The dip in the line travels with the mark, which hops over in an arc and lands.
        val here by animateFloatAsState(
            at[if (rtl) SIGN_UP_STEPS - 1 - step else step],
            tween(if (still) 0 else HOP_MS, easing = FastOutSlowInEasing),
            label = "wireDip",
        )
        val hop = remember { Animatable(1f) }
        var sitsOn by remember { mutableIntStateOf(step) }
        LaunchedEffect(step) {
            if (step == sitsOn || still) return@LaunchedEffect
            sitsOn = step
            hop.snapTo(0f)
            hop.animateTo(1f, tween(HOP_MS, easing = LinearEasing))
        }
        val markX = wide * here - 56.dp
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 390f
            val x = here * 390f
            // Heights stay in dp, like the mark and the names: on a wider phone the line must not sag onto the names.
            val ends = WIRE_ENDS.toPx()
            val low = WIRE_LOW.toPx()
            val line = Path().apply {
                moveTo(-6f * k, ends)
                quadraticTo(x / 2f * k, low, x * k, low)
                quadraticTo((x + 396f) / 2f * k, low, 396f * k, ends)
            }
            drawPath(line, Color.White.copy(alpha = 0.95f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxSize()) {
                // It sits a little bigger on the password step, as in the prototype.
                val grow by animateFloatAsState(if (step == 1) PASSWORD_STEP_SCALE else 1f, label = "wireMarkScale")
                val lift = liftOff(lifting)
                BrandMark(
                    size = 112.dp,
                    modifier = Modifier
                        .offset { IntOffset(markX.roundToPx(), MARK_TOP.roundToPx()) }
                        .graphicsLayer {
                            val up = sin(PI * hop.value).toFloat()
                            translationY = -HOP_HIGH.toPx() * up
                            rotationZ = HOP_TILT * sin(2 * PI * hop.value).toFloat()
                            scaleX = grow
                            scaleY = grow
                            transformOrigin = TransformOrigin(MARK_ORIGIN_X, MARK_ORIGIN_Y)
                            lifted(lift.value)
                        },
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 127.dp)) {
            names.forEachIndexed { i, name ->
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val fill by animateColorAsState(
                        when {
                            i < step -> Color.White
                            i == step -> Color(0xFFFFC23D)
                            else -> Color.White.copy(alpha = 0.28f)
                        },
                        tween(FADE_MS),
                        label = "stepDot",
                    )
                    Box(Modifier.size(22.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                        if (i < step) {
                            Icon(OkIcons.Check, contentDescription = null, tint = DONE_TICK, modifier = Modifier.size(13.dp))
                        } else {
                            Text(
                                "${i + 1}",
                                color = if (i == step) INK_ON_PALE else Color.White,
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

/**
 * What the password still needs, in words, then the rules as chips that turn
 * green as they are met. The first three are the rule; the last two make it stronger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PasswordRules(pw: String) {
    val met = listOf(
        pw.length >= PasswordRule.MIN_LENGTH,
        pw.any { it.isLowerCase() },
        pw.any { it.isDigit() },
        pw.any { it.isUpperCase() },
        pw.any { !it.isLetterOrDigit() },
    )
    val names = listOf(
        str(R.string.px_pw_x_characters, PasswordRule.MIN_LENGTH.toString()),
        str(R.string.px_pw_small_letter),
        str(R.string.px_pw_number),
        str(R.string.px_pw_capital_letter),
        str(R.string.px_pw_symbol),
    )
    val problem = PasswordRule.problem(pw)
    val still = rememberReducedMotion()
    val says = when {
        pw.isEmpty() -> PasswordRule.HINT
        problem != null -> problem
        met.count { it } == met.size -> str(R.string.px_pw_very_strong)
        met.count { it } == met.size - 1 -> str(R.string.px_pw_strong)
        else -> str(R.string.px_pw_good)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            says,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (pw.isNotEmpty() && problem == null) AUTH_GOOD_TEXT else TITLE_INK,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            names.forEachIndexed { i, name ->
                val on = met[i]
                val extra = i >= REQUIRED_RULES
                val shape = RoundedCornerShape(11.dp)
                val fill by animateColorAsState(
                    if (on) AUTH_GOOD else if (extra) Color.Transparent else AUTH_SOFT,
                    tween(CHIP_FADE_MS),
                    label = "ruleChip",
                )
                val words by animateColorAsState(if (on) Color.White else LABEL, tween(CHIP_FADE_MS), label = "ruleChipWords")
                // A rule that has just been met pops.
                val pop = remember { Animatable(1f) }
                LaunchedEffect(on) {
                    if (on && !still) {
                        pop.snapTo(CHIP_POP_FROM)
                        pop.animateTo(1f, tween(CHIP_POP_MS, easing = PopEasing))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .clip(shape)
                        .background(fill)
                        .then(if (!on && extra) Modifier.border(BorderStroke(1.5.dp, AUTH_LINE2), shape) else Modifier)
                        .padding(horizontal = 12.dp),
                ) {
                    if (on) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(name, color = words, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private const val CHIP_FADE_MS = 250
private const val CHIP_POP_MS = 400
private const val CHIP_POP_FROM = 0.8f

/** The rules a password must meet; the ones after them only make it stronger. */
private const val REQUIRED_RULES = 3

/** The prototype's signature, drawn in a box 330 wide and 132 tall. */
private const val SIGNATURE = "M30 82C46 34 62 22 68 38 74 58 46 96 60 96 78 96 82 58 95 58 104 58 90 92 105 90 119 88 121 54 " +
    "134 58 143 62 129 88 144 88 161 88 164 42 178 36 189 32 175 92 191 90 207 88 208 62 221 64 231 66 221 90 237 88 258 84 270 72 300 68"

/** Where the pen rests before signing and after, in the signature's own box. */
private val PEN_START = Offset(31f, 86f)
private val PEN_END = Offset(314f, 71f)

/** The drag starts 9% in and is done 80% of the width later; this much of it signs. */
private const val DRAG_LEAD = 0.09f
private const val DRAG_SPAN = 0.8f
private const val DRAG_DONE = 0.985f
private const val DRAG_NEARLY = 0.86f
private const val SIGNATURE_WIDTH = 330f
private const val SIGNATURE_HEIGHT = 132f
private const val SIGNATURE_STROKE = 3.6f

/**
 * Where the parent signs to agree: a dotted line in a white box with a pen on it.
 * Sliding the pen along the line writes the signature; a tap signs it too. Signed,
 * the edge turns green; another tap clears it.
 */
@Composable
internal fun SignBox(signed: Boolean, says: String, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val signature = remember { PathParser().parsePathString(SIGNATURE).toPath() }
    val measure = remember(signature) { PathMeasure().apply { setPath(signature, false) } }
    // How much of the signature the pen has written so far, 0 to 1.
    var written by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val still = rememberReducedMotion()
    // A tap writes the rest by itself with the pen following; a line let go half-way unwinds.
    val shown by animateFloatAsState(
        if (signed) 1f else written,
        when {
            still || dragging && !signed -> snap()
            signed -> tween((SIGN_ITSELF_MS * (1f - written)).toInt().coerceAtLeast(1), easing = FastOutSlowInEasing)
            else -> tween(UNWIND_MS)
        },
        label = "signature",
    )
    val edgeColor by animateColorAsState(if (signed) AUTH_GOOD else AUTH_LINE2, tween(SIGN_EDGE_MS), label = "signEdge")
    val edgeWidth by animateDpAsState(if (signed) 2.5.dp else 1.5.dp, tween(SIGN_EDGE_MS), label = "signEdgeWidth")
    val line = AUTH_LINE2
    val ink = TITLE_INK
    val goodText = AUTH_GOOD_TEXT
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AUTH_CARD)
            .border(BorderStroke(edgeWidth, edgeColor), shape)
            .toggleable(value = signed, role = Role.Checkbox, onValueChange = { written = 0f; onChange(it) })
            .pointerInput(signed) {
                if (signed) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        if (written > DRAG_NEARLY) onChange(true) else written = 0f
                    },
                    onDragCancel = {
                        dragging = false
                        written = 0f
                    },
                ) { change, _ ->
                    val along = ((change.position.x / size.width - DRAG_LEAD) / DRAG_SPAN).coerceIn(0f, 1f)
                    written = maxOf(written, along)
                    if (written >= DRAG_DONE) onChange(true)
                }
            }
            .semantics { contentDescription = says },
    ) {
        // The signature is always written left to right.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(SIGNATURE_WIDTH / SIGNATURE_HEIGHT)) {
                val k = maxWidth / SIGNATURE_WIDTH
                Canvas(Modifier.fillMaxSize()) {
                    val px = size.width / SIGNATURE_WIDTH
                    drawLine(
                        line,
                        start = Offset(24f * px, 104f * px),
                        end = Offset(306f * px, 104f * px),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx())),
                        cap = StrokeCap.Round,
                    )
                    if (shown > 0f) {
                        val part = Path()
                        measure.getSegment(0f, measure.length * shown, part, true)
                        scale(px, px, pivot = Offset.Zero) {
                            drawPath(part, ink, style = Stroke(width = SIGNATURE_STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
                // The pen: its tip on the line's start, on what is being written, or at the signature's end.
                val tip = when {
                    shown >= 1f -> PEN_END
                    shown > 0f -> measure.getPosition(measure.length * shown)
                    else -> PEN_START
                }
                Icon(
                    OkIcons.Edit,
                    contentDescription = null,
                    tint = AUTH_LINK,
                    modifier = Modifier.offset(x = k * tip.x, y = k * tip.y - PEN_SIZE).size(PEN_SIZE),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.heightIn(min = 36.dp).padding(bottom = 11.dp).clearAndSetSemantics { },
        ) {
            if (signed) Icon(OkIcons.Check, contentDescription = null, tint = goodText, modifier = Modifier.size(20.dp))
            Text(
                if (signed) str(R.string.px_signed_tap_to_clear) else str(R.string.py_slide_the_pen_along_the_line),
                color = if (signed) goodText else LABEL,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private const val SIGN_ITSELF_MS = 850
private const val UNWIND_MS = 250
private const val SIGN_EDGE_MS = 300
private const val FADE_MS = 300

/** The mark's hop from one step to the next: how long, how high, and how far it leans on the way. */
private const val HOP_MS = 620
private val HOP_HIGH = 46.dp
private const val HOP_TILT = 6f

private val PEN_SIZE = 26.dp
private val MARK_TOP = 17.dp

/** The line under the mark: where its ends hang from, and its lowest point, from the top of the box. */
private val WIRE_ENDS = 104.dp
private val WIRE_LOW = 122.dp
private val DONE_TICK = Color(0xFF1B5BE0)
private const val PASSWORD_STEP_SCALE = 1.16f

/** The mark grows from its feet: the middle of its width, nine tenths down. */
private const val MARK_ORIGIN_X = 0.5f
private const val MARK_ORIGIN_Y = 0.9f
