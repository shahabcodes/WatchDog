package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.AppTheme
import kotlinx.coroutines.launch

// A hidden password is a row of round dots, as in the design: each one drops into its place as its
// character is typed. The field under them is the real one: its own dots are only made invisible,
// so the caret, selection and what a screen reader hears are unchanged. Nothing typed is kept here,
// only how many characters there are.

/** The dots of one hidden password: where the field laid its characters out, and how far each dot has dropped. */
internal class PasswordDots(count: Int) {
    /** How the field laid out its own (unseen) dots: one place for each character. */
    var layout: TextLayoutResult? by mutableStateOf(null)

    /** One for each character: 0 as it starts to drop, 1 in its place. What was already there does not drop. */
    val drops = mutableStateListOf<Animatable<Float, AnimationVector1D>>().apply { repeat(count) { add(Animatable(1f)) } }
}

/** How far apart the field spreads its own dots, so the drawn ones stand about 16 dp from each other. */
internal val PASSWORD_DOT_SPACING = 8.sp

private val DOT_WIDE = 11.dp
private val DOT_TALL = 13.dp
private val DOT_FROM = 20.dp
private const val DOT_MS = 380
private const val DOT_TURN = -120f
private const val DOT_SMALL = 0.2f
private val DOT_EASING = CubicBezierEasing(0.3f, 1.9f, 0.5f, 1f)
private val DOT_INK = Color(0xFF14213D)
private const val DOT_INK_LIGHTER = 0.38f

/** The dots for a hidden password of [count] characters: a new character's dot drops in, a deleted one's goes. */
@Composable
internal fun rememberPasswordDots(count: Int): PasswordDots {
    val dots = remember { PasswordDots(count) }
    val still = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    LaunchedEffect(count) {
        while (dots.drops.size > count) dots.drops.removeAt(dots.drops.lastIndex)
        while (dots.drops.size < count) {
            val drop = Animatable(if (still) 1f else 0f)
            dots.drops.add(drop)
            if (!still) scope.launch { drop.animateTo(1f, tween(DOT_MS, easing = DOT_EASING)) }
        }
    }
    return dots
}

/**
 * Draws [dots] over the field's own text, one where each character was laid out. A password too long
 * for the field shows its end, as the field itself does while it is typed.
 */
@Composable
internal fun Modifier.passwordDots(dots: PasswordDots?): Modifier {
    if (dots == null) return this
    val ink = if (AppTheme.colors.dark) lerp(DOT_INK, Color.White, DOT_INK_LIGHTER) else DOT_INK
    return drawWithContent {
        drawContent()
        val layout = dots.layout ?: return@drawWithContent
        val places = minOf(dots.drops.size, layout.layoutInput.text.length)
        // Wider than the field: the field has scrolled to its end, which is on the left when it is written from the right.
        val toLeft = layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl
        val scrolled = if (toLeft) 0f else (layout.size.width - size.width).coerceAtLeast(0f)
        // Only across is cut off: a dot drops in from above the line of text.
        val room = DOT_FROM.toPx() * 2
        clipRect(left = 0f, top = -room, right = size.width, bottom = size.height + room) {
            for (i in 0 until places) {
                val box = layout.getBoundingBox(i)
                drawDot(Offset(box.center.x - scrolled, size.height / 2f), dots.drops[i].value, ink)
            }
        }
    }
}

/** One dot at [centre], [landed] of the way down: it comes from above, small and turned. */
private fun DrawScope.drawDot(centre: Offset, landed: Float, ink: Color) {
    val left = 1f - landed
    val grown = (DOT_SMALL + (1f - DOT_SMALL) * landed).coerceAtLeast(0f)
    val at = Offset(centre.x, centre.y - DOT_FROM.toPx() * left)
    withTransform({
        rotate(DOT_TURN * left, at)
        scale(grown, grown, at)
    }) {
        drawOval(ink, Offset(at.x - DOT_WIDE.toPx() / 2f, at.y - DOT_TALL.toPx() / 2f), Size(DOT_WIDE.toPx(), DOT_TALL.toPx()))
    }
}
