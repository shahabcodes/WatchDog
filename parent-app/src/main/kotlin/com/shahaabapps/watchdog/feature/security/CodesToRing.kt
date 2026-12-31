package com.shahaabapps.watchdog.feature.security

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// "I've saved them": the ten boxes of backup codes leave the page they were on, lose their words, and
// fly up to become the ten marks of the ring around the mark. Only a picture of the boxes: what was
// saved, and how many codes are left, is the view model's business.

/** One box of a backup code as it leaves: its words, its middle in the window, and its size. */
internal class LeavingCode(val text: String, val centre: Offset, val size: Size)

/** Where the backup codes stand on their page, and the ones on their way to the ring. */
@Stable
internal class CodesToRing {
    private val places = arrayOfNulls<LeavingCode>(CODES_IN_A_SET)

    /** The ring they land on. */
    val spin = RingSpin()

    var flying by mutableStateOf<List<LeavingCode>>(emptyList())
        private set

    fun standsAt(place: Int, code: String, at: LayoutCoordinates) {
        if (place !in places.indices) return
        places[place] = LeavingCode(code, at.centreInWindow(), Size(at.size.width.toFloat(), at.size.height.toFloat()))
    }

    /** All ten set off. Nothing flies for a set that is not ten, or when the phone asks for no motion ([still]). */
    fun leave(still: Boolean) {
        val all = places.filterNotNull()
        if (!still && all.size == CODES_IN_A_SET) flying = all
        places.fill(null)
    }

    /** They are in: the ring takes over, with a push. */
    fun landed() {
        flying = emptyList()
        spin.start()
    }
}

/** The boxes of [codes] on their way to the ring, whose sky will be [sky] tall. Says nothing to a screen reader. */
@Composable
internal fun BoxScope.CodesToRingLayer(codes: CodesToRing, sky: Dp) {
    val flying = codes.flying
    if (flying.isEmpty()) return
    var origin by remember { mutableStateOf(Offset.Zero) }
    var room by remember { mutableStateOf(IntSize.Zero) }
    val ways = remember(flying) { flying.map { Animatable(0f) } }
    val fades = remember(flying) { flying.map { Animatable(1f) } }
    LaunchedEffect(flying) {
        fades.forEachIndexed { i, fade ->
            launch { fade.animateTo(0f, tween(WORDS_MS, i * STEP_MS + WORDS_WAIT_MS, LinearEasing)) }
        }
        val last = ways.mapIndexed { i, way -> launch { way.animateTo(1f, tween(WAY_MS, i * STEP_MS, WAY_EASING)) } }
        last.forEach { it.join() }
        codes.landed()
    }
    val middle = with(LocalDensity.current) { Offset(room.width / 2f, (sky / 2 - RING_UP).toPx()) }
    val box = AppTheme.colors.card
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        contentAlignment = AbsoluteAlignment.TopLeft,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { room = it }
            .onGloballyPositioned { origin = it.positionInWindow() }
            .clearAndSetSemantics { },
    ) {
        flying.forEachIndexed { i, code ->
            FlyingCode(code, i, { ways[i].value }, { fades[i].value }, from = code.centre - origin, middle = middle, box = box, ink = ink)
        }
    }
}

@Composable
private fun FlyingCode(
    code: LeavingCode,
    place: Int,
    way: () -> Float,
    words: () -> Float,
    from: Offset,
    middle: Offset,
    box: Color,
    ink: Color,
) {
    val density = LocalDensity.current
    val wide = with(density) { code.size.width.toDp() }
    val tall = with(density) { code.size.height.toDp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .absoluteOffset {
                IntOffset((from.x - code.size.width / 2f).roundToInt(), (from.y - code.size.height / 2f).roundToInt())
            }
            .size(wide, tall)
            .graphicsLayer {
                val aside = SWING.toPx() * if (from.x < middle.x) -1 else 1
                val at = codeOnItsWay(from, ringPlace(place, middle, RING_REACH.toPx()), way(), aside)
                translationX = at.x - from.x
                translationY = at.y - from.y
                rotationZ = codeTurn(place, way(), leftSide = from.x < middle.x)
            }
            .drawBehind { flyingBox(way(), box) },
    ) {
        Text(
            code.text,
            style = OkType.label.copy(fontSize = 15.5.sp, lineHeight = 16.sp),
            color = ink,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer {
                alpha = words()
                scaleX = 1f - way()
                scaleY = 1f - way()
            },
        )
    }
}

/** The box itself: it draws in to the size of a mark, and turns white. */
private fun DrawScope.flyingBox(way: Float, box: Color) {
    val end = Size(CODE_MARK_WIDE.toPx(), CODE_MARK_TALL.toPx())
    val now = Size(size.width + (end.width - size.width) * way, size.height + (end.height - size.height) * way)
    val round = BOX_ROUND.toPx() + (CODE_MARK_ROUND.toPx() - BOX_ROUND.toPx()) * way
    val corner = Offset((size.width - now.width) / 2f, (size.height - now.height) / 2f)
    drawRoundRect(lerp(box, Color.White, way), topLeft = corner, size = now, cornerRadius = CornerRadius(round))
}

/** The middle of mark number [place] of a ring around [middle] that is [reach] from it to its marks: the first at the top. */
internal fun ringPlace(place: Int, middle: Offset, reach: Float): Offset {
    val turn = (place * STEP_DEGREES - QUARTER) * PI.toFloat() / HALF_TURN
    return Offset(middle.x + cos(turn) * reach, middle.y + sin(turn) * reach)
}

/** Where a box is, [k] of the way: half way over it is [aside] of the straight line. */
internal fun codeOnItsWay(from: Offset, to: Offset, k: Float, aside: Float): Offset {
    val between = Offset((from.x + to.x) / 2f + aside, (from.y + to.y) / 2f)
    if (k < BETWEEN_AT) return from + (between - from) * (k / BETWEEN_AT)
    return between + (to - between) * ((k - BETWEEN_AT) / (1f - BETWEEN_AT))
}

/** How far a box is turned: over to its side on the way up, and in the end the way its mark stands on the ring. */
private fun codeTurn(place: Int, k: Float, leftSide: Boolean): Float {
    val over = if (leftSide) -TURN_OVER else TURN_OVER
    if (k < BETWEEN_AT) return over * (k / BETWEEN_AT)
    return over + (place * STEP_DEGREES - over) * ((k - BETWEEN_AT) / (1f - BETWEEN_AT))
}

/** Each box takes 0.76 s, 42 ms after the one before; its words are gone in the first quarter of a second. */
private const val WAY_MS = 760
private const val STEP_MS = 42
private const val WORDS_MS = 240
private const val WORDS_WAIT_MS = 60
private val WAY_EASING = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)
private const val BETWEEN_AT = 0.45f
private const val TURN_OVER = 60f
private const val STEP_DEGREES = 36f
private const val QUARTER = 90f
private const val HALF_TURN = 180f
private val SWING = 40.dp
private val BOX_ROUND = 12.dp
