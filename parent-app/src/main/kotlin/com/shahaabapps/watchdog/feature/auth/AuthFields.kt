package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.PopEasing
import com.shahaabapps.core.ui.components.RisingLetters
import com.shahaabapps.core.ui.components.SettleEasing
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.components.shakeWhen
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// The signed-out screens in the prototype's own values, light and dark.
@Composable
private fun pick(light: Long, dark: Long): Color = Color(if (AppTheme.colors.dark) dark else light)

/** The main button, the same blue in both themes. */
private val BUTTON_BLUE = Color(0xFF2468EE)

/** The field being typed in, and words on a soft button. */
internal val NAVY: Color
    @Composable get() = pick(0xFF2468EE, 0xFF3F7DF4)

/** Links. */
internal val AUTH_LINK: Color
    @Composable get() = pick(0xFF1B5BE0, 0xFF9CC1FF)

/** "Show" and "Hide" at the end of a password field. */
internal val AUTH_SHOW: Color
    @Composable get() = pick(0xFF1B5BE0, 0xFFBDD4FC)
internal val TITLE_INK: Color
    @Composable get() = pick(0xFF14213D, 0xFFF3F7FF)

/** Second text. */
internal val LABEL: Color
    @Composable get() = pick(0xFF5B6780, 0xFFB4C0DA)
internal val AUTH_PAGE: Color
    @Composable get() = pick(0xFFF5F8FD, 0xFF0E1730)

/** Fields, keys and the boxes that are typed or signed in. */
internal val AUTH_CARD: Color
    @Composable get() = pick(0xFFFFFFFF, 0xFF17223F)
internal val AUTH_SOFT: Color
    @Composable get() = pick(0xFFEDF2F9, 0xFF22305A)
internal val AUTH_LINE: Color
    @Composable get() = pick(0xFFE7ECF4, 0xFF27365F)
internal val AUTH_LINE2: Color
    @Composable get() = pick(0xFFCBD5E4, 0xFF4A5E92)

/** "Strong", "Signed": green words on the page. */
internal val AUTH_GOOD_TEXT: Color
    @Composable get() = pick(0xFF137A56, 0xFF7BE3C4)
internal val AUTH_BAD: Color
    @Composable get() = pick(0xFFC4321F, 0xFFFFA99C)

/** The dark ink that stays dark on amber and on the pale tiles, whatever the theme. */
internal val INK_ON_PALE = Color(0xFF14213D)
internal val AUTH_GOOD = Color(0xFF137A56)
internal val AUTH_AMBER = Color(0xFFFFB01F)
private val BAD_EDGE = Color(0xFFE0463A)
private val SUN = Color(0xFFFFC22E)

/** The sky runs 25 degrees off straight down (CSS 155deg). */
private const val SKY_TILT_DEGREES = 25.0
private const val HALF = 2f

/** A gradient along the prototype's 155-degree line, whatever the shape of the box. */
internal fun skyBrush(colors: List<Color>, stops: List<Float>): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val tilt = Math.toRadians(SKY_TILT_DEGREES)
        val dx = sin(tilt).toFloat()
        val dy = cos(tilt).toFloat()
        val reach = (abs(size.width * dx) + abs(size.height * dy)) / HALF
        val centre = Offset(size.width / HALF, size.height / HALF)
        return LinearGradientShader(
            from = Offset(centre.x - dx * reach, centre.y - dy * reach),
            to = Offset(centre.x + dx * reach, centre.y + dy * reach),
            colors = colors,
            colorStops = stops,
        )
    }
}

private const val SKY_MID_STOP = 0.62f

/** The blue sky behind the mark, at the top of every signed-out screen. */
private val AUTH_SKY = skyBrush(listOf(Color(0xFF1F5FE6), Color(0xFF3B82F6), Color(0xFF7CC6FF)), listOf(0f, SKY_MID_STOP, 1f))
private val AUTH_SKY_DARK = skyBrush(listOf(Color(0xFF101B38), Color(0xFF1E2F60), Color(0xFF35529A)), listOf(0f, SKY_MID_STOP, 1f))

/** The sky for the theme: a night blue in the dark one. */
internal fun authSkyBrush(dark: Boolean): Brush = if (dark) AUTH_SKY_DARK else AUTH_SKY

private val BUBBLE = Color(0x21FFFFFF)
private val BUBBLE_BIG = 180.dp
private val BUBBLE_SMALL = 115.dp
private val BUBBLE_BIG_UP = 50.dp
private val BUBBLE_SMALL_UP = 49.dp

/** The sky with its two pale circles rising from the bottom edge. */
internal fun Modifier.authSky(dark: Boolean): Modifier = this
    .clipToBounds()
    .background(authSkyBrush(dark))
    .drawBehind {
        val middle = size.width / HALF
        drawCircle(BUBBLE, radius = BUBBLE_BIG.toPx(), center = Offset(middle, size.height - BUBBLE_BIG_UP.toPx()))
        drawCircle(BUBBLE, radius = BUBBLE_SMALL.toPx(), center = Offset(middle, size.height - BUBBLE_SMALL_UP.toPx()))
    }

/** How wide the closed eyes are drawn, in the mark's own units. */
private const val EYE_STROKE = 0.17f
private const val SUN_EYE_STROKE = 0.14f

private const val ARRIVE_POP_MS = 600
private const val HEAD_WAIT_MS = 150
private const val SUN_WAIT_MS = 400
private const val SMILE_MS = 700
private const val SMILE_WAIT_MS = 750

/** Below this much open, the lids are drawn in place of the flattened eyes. */
private const val LIDS_SHOW = 0.3f

/** How far the eyes move for a look aside, in the mark's own units. */
private const val GLANCE_REACH = 0.13f

/**
 * The mark: a head, a small sun and a wide smile, drawn so it stays sharp at any size.
 * [size] is the width of its box; the drawing itself fills about four fifths of it.
 * It is alive while it waits: it sways a little, blinks and now and then looks aside
 * (see MarkLife.kt), and stays still under reduced motion.
 */
@Composable
internal fun BrandMark(
    size: Dp,
    modifier: Modifier = Modifier,
    eyesClosed: Boolean = false,
    arriving: Boolean = false,
    mood: MarkMood? = null,
) {
    val life = rememberMarkLife()
    val still = rememberReducedMotion()
    // Arriving (the opening page): the head pops in, then the sun, then the smile draws itself.
    val arrive = arriving && !still
    val headIn = remember { Animatable(if (arrive) 0f else 1f) }
    val sunIn = remember { Animatable(if (arrive) 0f else 1f) }
    val smileIn = remember { Animatable(if (arrive) 0f else 1f) }
    if (arrive) {
        LaunchedEffect(Unit) {
            launch { headIn.animateTo(1f, tween(ARRIVE_POP_MS, HEAD_WAIT_MS, PopEasing)) }
            launch { sunIn.animateTo(1f, tween(ARRIVE_POP_MS, SUN_WAIT_MS, PopEasing)) }
            smileIn.animateTo(1f, tween(SMILE_MS, SMILE_WAIT_MS, FastOutSlowInEasing))
        }
    }
    // 0 = eyes open, 1 = shut. They close quickly and spring open.
    val shut by animateFloatAsState(
        if (eyesClosed || mood?.eyesClosed == true) 1f else 0f,
        animationSpec = if (still) tween(0) else spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "markEyes",
    )
    val moves = rememberMarkMoves(mood, still)
    Canvas(modifier.size(width = size, height = size * (2.6f / 2.7f)).pokes(mood)) {
        // The prototype's drawing: a box from -1.35,-1.3 that is 2.7 wide and 2.6 tall.
        val u = this.size.width / 2.7f
        val ox = 1.35f * u
        val oy = 1.3f * u
        val now = life?.value
        val shaking = moves.shake.value
        val lean = if (shaking > 0f) MARK_SHAKE_LEAN else moves.lean.value + moves.nudge.value
        val squash = moves.squash.value
        // The whole mark sways about its middle, hops and squashes as it lands; the eyes alone blink and look aside.
        withTransform({
            translate(top = -markHop(moves.hop.value) * HOP_SHARE * u)
            rotate((if (now == null) 0f else markSway(now)) + lean, pivot = Offset(ox, oy))
            scale(1f + SQUASH_WIDE * squash, 1f - SQUASH_FLAT * squash, pivot = Offset(ox, oy))
        }) {
            val smile = Path().apply {
                moveTo(ox - 0.92f * u, oy + 0.02f * u)
                cubicTo(ox - 0.72f * u, oy + 0.98f * u, ox + 0.70f * u, oy + 1.02f * u, ox + 0.94f * u, oy + 0.10f * u)
            }
            if (smileIn.value >= 1f) {
                drawPath(smile, Color.White, style = Stroke(width = 0.37f * u, cap = StrokeCap.Round))
            } else if (smileIn.value > 0f) {
                val measure = PathMeasure().apply { setPath(smile, false) }
                val part = Path()
                measure.getSegment(0f, measure.length * smileIn.value, part, true)
                drawPath(part, Color.White, style = Stroke(width = 0.37f * u, cap = StrokeCap.Round))
            }
            val open = (1f - shut).coerceIn(0f, 1f)
            val glance = if (now == null) 0f else markGlance(now)
            val looks = if (shaking > 0f) markShakeLook(shaking) else moves.look.value + glance
            val aside = looks.coerceIn(-1f, 1f) * GLANCE_REACH * u
            if (open < LIDS_SHOW) {
                // It does not look while a password is typed: two closed lids in place of the head and the sun.
                val lid = Path().apply {
                    moveTo(ox - 0.68f * u, oy - 0.40f * u)
                    quadraticTo(ox - 0.36f * u, oy - 0.10f * u, ox - 0.04f * u, oy - 0.40f * u)
                }
                val sunLid = Path().apply {
                    moveTo(ox + 0.22f * u, oy - 0.18f * u)
                    quadraticTo(ox + 0.44f * u, oy + 0.02f * u, ox + 0.66f * u, oy - 0.18f * u)
                }
                drawPath(lid, Color.White, style = Stroke(width = EYE_STROKE * u, cap = StrokeCap.Round))
                drawPath(sunLid, SUN, style = Stroke(width = SUN_EYE_STROKE * u, cap = StrokeCap.Round))
            } else {
                // Closing, the head and the sun flatten towards their lids; a blink flattens them for a moment.
                val lids = open * (if (now == null) 1f else markBlink(now))
                val head = 0.36f * u * headIn.value.coerceAtLeast(0f)
                val sun = 0.235f * u * sunIn.value.coerceAtLeast(0f)
                drawOval(Color.White, Offset(ox - 0.36f * u - head + aside, oy - 0.36f * u - head * lids), Size(head * 2, head * 2 * lids))
                drawOval(SUN, Offset(ox + 0.44f * u - sun + aside, oy - 0.14f * u - sun * lids), Size(sun * 2, sun * 2 * lids))
            }
        }
    }
}

/** A tap on a mark that has a [mood] makes it hop. Nothing is said of it to a screen reader. */
private fun Modifier.pokes(mood: MarkMood?): Modifier =
    if (mood == null) this else pointerInput(mood) { detectTapGestures { mood.poke() } }

/** The mark's springs: where its eyes and head are on the way to what its mood asks, and its hop and head-shake. */
private class MarkMoves(
    val look: State<Float>,
    val lean: State<Float>,
    val nudge: Animatable<Float, AnimationVector1D>,
    val shake: Animatable<Float, AnimationVector1D>,
    val hop: Animatable<Float, AnimationVector1D>,
    val squash: Animatable<Float, AnimationVector1D>,
)

@Composable
private fun rememberMarkMoves(mood: MarkMood?, still: Boolean): MarkMoves {
    val look = animateFloatAsState(
        mood?.look ?: 0f,
        if (still) snap() else spring(LOOK_DAMPING, LOOK_STIFF),
        label = "markLook",
    )
    val lean = animateFloatAsState(
        mood?.lean ?: 0f,
        if (still) snap() else spring(LEAN_DAMPING, LEAN_STIFF),
        label = "markLean",
    )
    val nudge = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }
    val shakes = mood?.shakes ?: 0
    val pokes = mood?.pokes ?: 0
    val nudges = mood?.nudges ?: 0
    LaunchedEffect(shakes) {
        if (shakes == 0 || still) return@LaunchedEffect
        shake.snapTo(SHAKE_STARTS)
        shake.animateTo(MARK_SHAKE_S, tween((MARK_SHAKE_S * MILLIS_IN_SECOND).toInt(), easing = LinearEasing))
        shake.snapTo(0f)
    }
    LaunchedEffect(pokes) {
        if (pokes == 0 || still) return@LaunchedEffect
        hop.snapTo(0f)
        hop.animateTo(MARK_HOP_S, tween((MARK_HOP_S * MILLIS_IN_SECOND).toInt(), easing = LinearEasing))
        hop.snapTo(0f)
        // It lands with weight: a squash that springs back.
        squash.snapTo(0f)
        squash.animateTo(0f, spring(SQUASH_DAMPING, SQUASH_STIFF), initialVelocity = SQUASH_KICK)
    }
    LaunchedEffect(nudges) {
        if (nudges == 0 || still) return@LaunchedEffect
        nudge.animateTo(0f, spring(LEAN_DAMPING, LEAN_STIFF), initialVelocity = NUDGE_KICK * (mood?.look ?: 0f))
    }
    return remember(look, lean) { MarkMoves(look, lean, nudge, shake, hop, squash) }
}

/** The prototype's springs, as a damping ratio and a stiffness: eyes 320 / 21, head 170 / 14, squash 420 / 17. */
private const val LOOK_STIFF = 320f
private const val LOOK_DAMPING = 0.587f
private const val LEAN_STIFF = 170f
private const val LEAN_DAMPING = 0.537f
private const val SQUASH_STIFF = 420f
private const val SQUASH_DAMPING = 0.415f

/** How hard it lands from a hop, and how hard a typed key pushes its head, in what they move a second. */
private const val SQUASH_KICK = 3.96f
private const val NUDGE_KICK = 10f

/** A squash makes it this much wider and flatter. */
private const val SQUASH_WIDE = 0.35f
private const val SQUASH_FLAT = 0.7f

/** A hop of 36 in the prototype is this many of the mark's own units. */
private const val HOP_SHARE = 0.012f
private const val MILLIS_IN_SECOND = 1000
private const val SHAKE_STARTS = 0.001f

/**
 * The mark, small, on the strip of sky that is left while the keyboard is up, clear of the sheet
 * that rides [sheetOverlap] over it: there too it shuts its eyes while a hidden password is typed.
 */
@Composable
internal fun BoxScope.TypingMark(eyesClosed: Boolean, sheetOverlap: Dp, mood: MarkMood? = null) {
    BrandMark(
        size = TYPING_MARK,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = sheetOverlap + TYPING_MARK_GAP),
        eyesClosed = eyesClosed,
        mood = mood,
    )
}

private val TYPING_MARK = 56.dp
private val TYPING_MARK_GAP = 4.dp

/** The title at the top of a sheet: 29 sp. */
@Composable
internal fun SheetTitle(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    RisingLetters(
        text,
        style = OkType.sheetTitle.copy(fontSize = 29.sp, lineHeight = 32.sp),
        color = TITLE_INK,
        textAlign = textAlign,
        modifier = modifier.rise().semantics { heading() },
    )
}

/** The line under a title, in the second text colour. */
@Composable
internal fun Mut(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(text, fontSize = 16.sp, lineHeight = 22.sp, color = LABEL, textAlign = textAlign, modifier = modifier.rise())
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TITLE_INK)
}

/** What went wrong, under the field it is about. */
@Composable
internal fun FieldError(text: String) {
    Text(text, color = AUTH_BAD, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.rise())
}

/**
 * A white box with a thin line, 58 dp tall; the line turns blue while typing and red on a mistake.
 * It shakes as it turns wrong, and once more each time [again] changes while it is. With [dots] it
 * is a hidden password: its characters are drawn as the round dots that drop in. The keyboard's own
 * key goes to the next field, or on the last one does what the page's button does ([onDone]).
 */
@Composable
internal fun LhField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    onFocus: ((Boolean) -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    again: Any? = null,
    dots: PasswordDots? = null,
    onDone: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    if (onFocus != null) LaunchedEffect(focused) { onFocus(focused) }
    val words = LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium, color = TITLE_INK)
    val shape = RoundedCornerShape(18.dp)
    val edgeColor by animateColorAsState(
        when {
            isError -> BAD_EDGE
            focused -> NAVY
            else -> AUTH_LINE2
        },
        tween(EDGE_MS),
        label = "fieldEdge",
    )
    val edgeWidth by animateDpAsState(if (isError || focused) 2.5.dp else 1.5.dp, tween(EDGE_MS), label = "fieldEdgeWidth")
    val edge = BorderStroke(edgeWidth, edgeColor)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        // The field's own dots only keep the places: the ones that are seen are drawn over them.
        textStyle = if (dots == null) words else words.copy(color = Color.Transparent, letterSpacing = PASSWORD_DOT_SPACING),
        onTextLayout = { dots?.layout = it },
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
        ),
        keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions(onDone = { onDone() }),
        interactionSource = interaction,
        cursorBrush = SolidColor(NAVY),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .shakeWhen(isError, again)
            .clip(shape)
            .background(AUTH_CARD)
            .border(edge, shape),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 17.dp)) {
                Box(Modifier.weight(1f).padding(end = 4.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = LABEL.copy(alpha = 0.8f), fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                    Box(Modifier.passwordDots(dots)) { inner() }
                }
                trailing?.invoke()
            }
        },
    )
}

private const val EDGE_MS = 200

/** The green tick at the end of a field once what is in it is right. It keeps its place while hidden. */
@Composable
internal fun FieldTick(on: Boolean) {
    val still = rememberReducedMotion()
    val grow by animateFloatAsState(if (on) 1f else 0f, tween(if (still) 0 else TICK_POP_MS, easing = PopEasing), label = "tickPop")
    val drawn by animateFloatAsState(
        if (on) 1f else 0f,
        tween(if (still) 0 else TICK_DRAW_MS, delayMillis = if (still || !on) 0 else TICK_DRAW_WAIT_MS),
        label = "tickDraw",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 14.dp)
            .size(30.dp)
            .graphicsLayer { scaleX = grow.coerceAtLeast(0f); scaleY = grow.coerceAtLeast(0f) }
            .clip(CircleShape)
            .background(AUTH_GOOD),
    ) {
        CheckStroke(drawn, Color.White, Modifier.size(19.dp))
    }
}

private const val TICK_POP_MS = 350
private const val TICK_DRAW_MS = 300
private const val TICK_DRAW_WAIT_MS = 120

/** A tick drawn as one stroke, [drawn] of the way along: 0 is nothing, 1 the whole tick. */
@Composable
internal fun CheckStroke(drawn: Float, color: Color, modifier: Modifier = Modifier, stroke: Float = 3.2f) {
    Canvas(modifier) {
        if (drawn <= 0f) return@Canvas
        // The prototype's tick in a 24 box: 5,12.5 -> 10,17.5 -> 19,7.
        val k = size.width / 24f
        val whole = Path().apply {
            moveTo(5f * k, 12.5f * k)
            lineTo(10f * k, 17.5f * k)
            lineTo(19f * k, 7f * k)
        }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * drawn.coerceIn(0f, 1f), part, true)
        drawPath(part, color, style = Stroke(width = stroke * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * A password field with "Show" at its end. With [matches] set it is the second
 * password: the tick shows once both are the same, in place of "Show".
 * [onHiding] hears whether a hidden password is being typed (the mark closes its eyes), and
 * [onPeeking] whether a shown one is (it peeks).
 */
@Composable
internal fun LhPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isError: Boolean = false,
    matches: Boolean? = null,
    onHiding: ((Boolean) -> Unit)? = null,
    onPeeking: ((Boolean) -> Unit)? = null,
    again: Any? = null,
    onDone: (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    // Hidden, each character is a round dot that drops into its place.
    val dots = rememberPasswordDots(value.length)
    if (onHiding != null) LaunchedEffect(focused, visible) { onHiding(focused && !visible) }
    if (onPeeking != null) LaunchedEffect(focused, visible) { onPeeking(focused && visible) }
    val says = if (visible) str(R.string.p_hide_password) else str(R.string.p_show_password)
    LhField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        isError = isError,
        onFocus = { focused = it },
        again = again,
        dots = dots.takeUnless { visible },
        onDone = onDone,
        trailing = {
            if (matches != null) {
                FieldTick(matches)
            } else {
                Text(
                    if (visible) str(com.shahaabapps.core.ui.R.string.ui_hide) else str(com.shahaabapps.core.ui.R.string.ui_show),
                    color = AUTH_SHOW,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(end = 7.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { visible = !visible }
                        .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
                        .padding(horizontal = 13.dp, vertical = 14.dp)
                        .semantics { contentDescription = says },
                )
            }
        },
    )
}

/**
 * The main button of a signed-out screen: 58 dp for the one that finishes a page, 54 dp for the others.
 * While [loading] it is a circle with a spinner; once [done] (what it sent was taken) the circle turns
 * green and a tick pops in where the spinner was.
 */
@Composable
internal fun AuthButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    tall: Boolean = true,
    soft: Boolean = false,
    done: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val still = rememberReducedMotion()
    val scale by animateFloatAsState(
        if (pressed && enabled && !loading) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "authButtonScale",
    )
    // Busy, the button draws itself in to a circle and its words give way to the spinner.
    val busy by animateFloatAsState(
        if (loading) 1f else 0f,
        tween(if (still) 0 else BUTTON_MORPH_MS, easing = SettleEasing),
        label = "authButtonBusy",
    )
    val ticked by animateFloatAsState(
        if (done) 1f else 0f,
        tween(if (still || !done) 0 else BUTTON_TICK_MS, easing = PopEasing),
        label = "authButtonTick",
    )
    val ground by animateColorAsState(
        if (done) AUTH_GOOD else if (soft) AUTH_SOFT else BUTTON_BLUE,
        tween(if (still || !done) 0 else BUTTON_TICK_MS),
        label = "authButtonGround",
    )
    val tallness = if (tall) 58.dp else 54.dp
    Box(
        modifier = Modifier
            .rise()
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val full = constraints.maxWidth
                val round = tallness.roundToPx()
                val wide = (full + (round - full) * busy.coerceIn(0f, 1f)).toInt().coerceIn(round.coerceAtMost(full), full)
                val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                layout(full, placeable.height) { placeable.place((full - wide) / 2, 0) }
            }
            .heightIn(min = tallness)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled || loading) 1f else 0.42f)
            .clip(RoundedCornerShape(lerp(18.dp, tallness / 2, busy.coerceIn(0f, 1f))))
            .background(ground)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp * (1f - busy.coerceIn(0f, 1f)), vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (busy > 0f && !done) {
            CircularProgressIndicator(
                color = if (soft) NAVY else Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp).graphicsLayer { alpha = busy.coerceIn(0f, 1f) },
            )
        }
        if (done) {
            Icon(
                OkIcons.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp).graphicsLayer {
                    val size = TICK_FROM + (1f - TICK_FROM) * ticked
                    scaleX = size
                    scaleY = size
                    alpha = ticked.coerceIn(0f, 1f)
                },
            )
        }
        if (busy < 1f) {
            Text(
                text,
                color = if (soft) TITLE_INK else Color.White,
                fontSize = if (tall) 18.sp else 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = if (busy > 0f) 1 else Int.MAX_VALUE,
                softWrap = busy == 0f,
                modifier = Modifier.graphicsLayer {
                    val gone = (busy * LABEL_LEAVES).coerceIn(0f, 1f)
                    alpha = 1f - gone
                    scaleX = 1f - LABEL_SHRINK * gone
                    scaleY = 1f - LABEL_SHRINK * gone
                },
            )
        }
    }
}

private const val BUTTON_MORPH_MS = 420

/** The tick of a button whose word was taken: it pops in from this size, in this long, as the button turns green. */
private const val BUTTON_TICK_MS = 300
private const val TICK_FROM = 0.3f

/** The words are gone by a third of the way to the circle. */
private const val LABEL_LEAVES = 3f
private const val LABEL_SHRINK = 0.4f

/** A link in the words of a sheet: "Forgot password?", "Create an account". */
@Composable
internal fun AuthLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        color = AUTH_LINK,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
    )
}

/** A centred line that ends in a link: "New here? Create an account". */
@Composable
internal fun AuthLinkLine(lead: String, link: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.rise().fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(lead.trim(), color = LABEL, fontSize = 16.sp)
        Spacer(Modifier.width(5.dp))
        AuthLink(link, onClick)
    }
}

/** A quiet notice with an icon: soft fill, 18 dp corners. */
@Composable
internal fun AuthNote(icon: ImageVector, tint: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .rise()
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AUTH_SOFT)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(3.dp).size(26.dp))
        Text(text, color = TITLE_INK, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
    }
}
