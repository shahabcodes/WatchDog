package com.shahaabapps.watchdog.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.breathingEdge
import com.shahaabapps.core.ui.components.popWhen
import com.shahaabapps.core.ui.components.shakeWhen
import com.shahaabapps.core.ui.components.waitingBreath
import com.shahaabapps.core.ui.theme.AppTheme
import kotlinx.coroutines.delay

/**
 * A segmented one-time-code field: [length] rounded boxes that accept only digits. Backed by a
 * single hidden text field so the number keypad and paste both work. Each number pops as it lands
 * and the box that waits for the next one breathes. With [wrong] the row shakes its head, shows
 * red and then empties: the next number typed starts a new code.
 */
@Composable
fun OtpInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
    wrong: Boolean = false,
) {
    CodeBoxes(
        look = CodeBoxesLook(shown = value.filter(Char::isDigit).take(length), length = length, wrong = wrong),
        typed = value,
        onTyped = { onValueChange(nextCode(value, it, length, wrong)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = modifier,
    )
}

/**
 * The code a child's phone shows as text, typed here: [length] boxes in two halves, letters and
 * numbers, capitals. [typed] is kept as it was typed (a space or a dash in the middle is fine) and
 * the boxes show [pairingCodeShown] of it. [hint] is drawn faintly in the empty boxes.
 */
@Composable
fun PairingCodeInput(
    typed: String,
    onTyped: (String) -> Unit,
    length: Int,
    modifier: Modifier = Modifier,
    hint: String = "",
    wrong: Boolean = false,
    onGo: () -> Unit = {},
) {
    CodeBoxes(
        look = CodeBoxesLook(
            shown = pairingCodeShown(typed, length),
            length = length,
            wrong = wrong,
            split = length / 2,
            hint = pairingCodeShown(hint, length),
        ),
        typed = typed,
        // Nothing is taken past the last box, so what the boxes show is what will be sent.
        onTyped = { onTyped(pairingCodeTyped(it, length)) },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Go,
        ),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        modifier = modifier,
    )
}

/** What the boxes show of a typed pairing code: its letters and numbers, as capitals, [length] at most. */
internal fun pairingCodeShown(typed: String, length: Int): String = typed.uppercase().filter { it.isLetterOrDigit() }.take(length)

/** [typed] up to its first [length] letters and numbers; what is typed between them (a space, a dash) stays. */
internal fun pairingCodeTyped(typed: String, length: Int): String {
    var taken = 0
    return typed.takeWhile { !it.isLetterOrDigit() || taken++ < length }
}

/**
 * What a numbers-only code becomes when its field reports [typed]: the digits, [length] at most.
 * After a [wrong] full code ([old]) the row has emptied itself, so a number typed then starts a
 * new code and deleting leaves it empty.
 */
internal fun nextCode(old: String, typed: String, length: Int, wrong: Boolean): String {
    val digits = typed.filter(Char::isDigit)
    if (!wrong || old.length < length) return digits.take(length)
    return if (digits.length > old.length) digits.drop(old.length).take(length) else ""
}

/** What a row of code boxes shows: the characters in them, how many boxes, and how they are grouped. */
internal class CodeBoxesLook(
    val shown: String,
    val length: Int,
    val wrong: Boolean = false,
    /** A wider gap after this many boxes; 0 for none. */
    val split: Int = 0,
    /** Drawn faintly in the boxes that are still empty. */
    val hint: String = "",
)

@Composable
private fun CodeBoxes(
    look: CodeBoxesLook,
    typed: String,
    onTyped: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // A wrong code stays a moment in red, then the row empties itself.
    val full = look.shown.length == look.length
    var emptied by remember { mutableStateOf(false) }
    LaunchedEffect(look.wrong, look.shown) {
        emptied = false
        if (look.wrong && full) {
            delay(WRONG_SHOWS_MS)
            emptied = true
        }
    }
    val shown = if (emptied && look.wrong && full) "" else look.shown
    BasicTextField(
        value = typed,
        onValueChange = onTyped,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = modifier.focusRequester(focus),
        decorationBox = {
            // A code reads left to right in every language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (look.length > WIDE_ROW) 6.dp else 10.dp),
                    modifier = Modifier.shakeWhen(look.wrong),
                ) {
                    repeat(look.length) { i ->
                        if (look.split > 0 && i == look.split) Spacer(Modifier.width(6.dp))
                        CodeBox(
                            ch = shown.getOrNull(i),
                            hint = look.hint.getOrNull(i),
                            active = i == shown.length,
                            wrong = look.wrong && full && !emptied,
                            small = look.length > WIDE_ROW,
                        )
                    }
                }
            }
        },
    )
}

/** One box: its character, popping as it lands; while it waits for the next one its edge and a caret breathe. */
@Composable
private fun RowScope.CodeBox(ch: Char?, hint: Char?, active: Boolean, wrong: Boolean, small: Boolean) {
    val shape = RoundedCornerShape(BOX_CORNER)
    val accent = AppTheme.colors.accent
    val borderColor by animateColorAsState(
        when {
            wrong -> AppTheme.colors.destructive
            active -> accent.copy(alpha = 0f)
            ch != null -> accent.copy(alpha = 0.5f)
            else -> AppTheme.colors.separator
        },
        tween(BOX_COLOUR_MS),
        label = "otpBorder",
    )
    val breath = waitingBreath(active)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(1f)
            .height(56.dp)
            .clip(shape)
            .background(AppTheme.colors.separator.copy(alpha = 0.18f))
            .border(2.dp, borderColor, shape)
            .then(if (active) Modifier.breathingEdge(breath, accent, 2.dp, BOX_CORNER) else Modifier),
    ) {
        val size = if (small) 21.sp else 24.sp
        when {
            ch != null -> Text(
                ch.toString(),
                color = if (wrong) AppTheme.colors.destructive else MaterialTheme.colorScheme.onSurface,
                fontSize = size,
                lineHeight = size,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.popWhen(ch),
            )
            // The caret: a short bar that comes and goes with the edge.
            active -> Box(
                Modifier
                    .size(width = 2.dp, height = 24.dp)
                    .graphicsLayer { alpha = breath.value }
                    .background(accent),
            )
            hint != null -> Text(
                hint.toString(),
                color = AppTheme.colors.secondaryLabel.copy(alpha = HINT_ALPHA),
                fontSize = size,
                lineHeight = size,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/** How long a wrong code stays, red, before the row empties: the shake and a moment more. */
private const val WRONG_SHOWS_MS = 650L
private const val BOX_COLOUR_MS = 200
private const val HINT_ALPHA = 0.45f

/** From this many boxes on they sit closer and their characters are a little smaller. */
private const val WIDE_ROW = 6
private val BOX_CORNER = 14.dp
