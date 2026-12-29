package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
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
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** How many steps creating an account has: e-mail, password, agree. */
internal const val SIGN_UP_STEPS = 3

/**
 * The three steps on the sky: a white line that dips where the parent is, the
 * mark sitting on it there, and the steps' names under it.
 */
@Composable
internal fun StepWire(step: Int, modifier: Modifier = Modifier) {
    val names = listOf(str(R.string.p_email), str(R.string.p_password), str(R.string.px_step_agree))
    // The line and the mark keep their left-to-right order; the names follow the language.
    BoxWithConstraints(modifier.fillMaxWidth().height(150.dp)) {
        val wide = maxWidth
        // The prototype puts the steps at 68, 195 and 322 of 390.
        val at = listOf(68f / 390f, 195f / 390f, 322f / 390f)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val here = at[if (rtl) SIGN_UP_STEPS - 1 - step else step]
        val markX by animateDpAsState(wide * here - 56.dp, label = "wireMark")
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 390f
            val x = here * 390f
            val line = Path().apply {
                moveTo(-6f * k, 104f * k)
                quadraticTo(x / 2f * k, 122f * k, x * k, 122f * k)
                quadraticTo((x + 396f) / 2f * k, 122f * k, 396f * k, 104f * k)
            }
            drawPath(line, Color.White.copy(alpha = 0.95f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxSize()) {
                BrandMark(size = 112.dp, modifier = Modifier.offset { IntOffset(markX.roundToPx(), MARK_TOP.roundToPx()) })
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
                        i == step -> Color(0xFFFFC23D)
                        else -> Color.White.copy(alpha = 0.28f)
                    }
                    Box(Modifier.size(22.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                        if (i < step) {
                            Icon(OkIcons.Check, contentDescription = null, tint = AUTH_LINK, modifier = Modifier.size(13.dp))
                        } else {
                            Text(
                                "${i + 1}",
                                color = if (i == step) TITLE_INK else Color.White,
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
            color = if (pw.isNotEmpty() && problem == null) AUTH_GOOD else TITLE_INK,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            names.forEachIndexed { i, name ->
                val on = met[i]
                val extra = i >= REQUIRED_RULES
                val shape = RoundedCornerShape(11.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(shape)
                        .background(if (on) AUTH_GOOD else if (extra) Color.Transparent else AUTH_SOFT)
                        .then(if (!on && extra) Modifier.border(BorderStroke(1.5.dp, AUTH_LINE2), shape) else Modifier)
                        .padding(horizontal = 12.dp),
                ) {
                    if (on) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(name, color = if (on) Color.White else LABEL, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** The rules a password must meet; the ones after them only make it stronger. */
private const val REQUIRED_RULES = 3

/** The prototype's signature, drawn in a box 330 wide and 132 tall. */
private const val SIGNATURE = "M30 82C46 34 62 22 68 38 74 58 46 96 60 96 78 96 82 58 95 58 104 58 90 92 105 90 119 88 121 54 " +
    "134 58 143 62 129 88 144 88 161 88 164 42 178 36 189 32 175 92 191 90 207 88 208 62 221 64 231 66 221 90 237 88 258 84 270 72 300 68"

/**
 * Where the parent signs to agree: a dotted line in a white box. A tap signs it
 * (the edge turns green and the signature is drawn); another tap clears it.
 */
@Composable
internal fun SignBox(signed: Boolean, says: String, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val signature = remember { PathParser().parsePathString(SIGNATURE).toPath() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(if (signed) BorderStroke(2.5.dp, AUTH_GOOD) else BorderStroke(1.5.dp, AUTH_LINE2), shape)
            .toggleable(value = signed, role = Role.Checkbox, onValueChange = onChange)
            .semantics { contentDescription = says }
            .padding(bottom = 11.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(330f / 132f)) {
            val k = size.width / 330f
            drawLine(
                AUTH_LINE2,
                start = Offset(24f * k, 104f * k),
                end = Offset(306f * k, 104f * k),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 7.dp.toPx())),
                cap = StrokeCap.Round,
            )
            if (signed) {
                scale(k, k, pivot = Offset.Zero) {
                    drawPath(signature, TITLE_INK, style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.clearAndSetSemantics { },
        ) {
            if (signed) Icon(OkIcons.Check, contentDescription = null, tint = AUTH_GOOD, modifier = Modifier.size(20.dp))
            Text(
                if (signed) str(R.string.px_signed_tap_to_clear) else str(R.string.px_tap_the_line_to_sign),
                color = if (signed) AUTH_GOOD else LABEL,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private val MARK_TOP = 17.dp
