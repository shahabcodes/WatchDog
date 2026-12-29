package com.shahaabapps.watchdog.feature.security

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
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
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.BrandMark
import com.shahaabapps.watchdog.feature.auth.TOTP_CODE_LENGTH
import com.shahaabapps.watchdog.feature.auth.authSky
import kotlinx.coroutines.delay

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
)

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
) {
    val context = LocalContext.current
    val code = state.code
    val type: (String) -> Unit = { typed ->
        val digits = typed.filter(Char::isDigit).take(TOTP_CODE_LENGTH)
        onCode(digits)
        if (digits.length == TOTP_CODE_LENGTH) onComplete()
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        // The keys shrink on a short phone, as in the prototype: between 44 and 58 dp.
        val keyHeight = ((maxHeight - KEYS_FROM) * KEYS_SHARE).coerceIn(44.dp, 58.dp)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f).authSky(AppTheme.colors.dark)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(start = 22.dp, end = 22.dp, top = 68.dp, bottom = 24.dp),
                ) {
                    Text(
                        state.title,
                        style = OkType.sheetTitle.copy(fontSize = 28.sp, lineHeight = 31.sp),
                        color = Color.White,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        state.error ?: state.line,
                        color = if (state.error != null) ERROR_ON_SKY else Color.White.copy(alpha = LINE_ON_SKY),
                        fontSize = 16.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = if (state.error != null) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    CodeTiles(code)
                }
                OkSkyBack(onBack, Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp))
            }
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
                    onDigit = { if (code.length < TOTP_CODE_LENGTH) type(code + it) else if (state.error != null) type(it) },
                    onPaste = { clipboardText(context).takeIf { it.any(Char::isDigit) }?.let(type) },
                    onDelete = { onCode(code.dropLast(1)) },
                )
                below?.invoke(this)
            }
        }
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
private val AMBER = Color(0xFFFFB01F)

/** The six blues of the tiles, first to last. */
private val TILE_BLUES = listOf(
    Color(0xFF1B5BE0), Color(0xFF2468EE), Color(0xFF2F7BFF), Color(0xFF3F8BFF), Color(0xFF5A9DFF), Color(0xFF6FAEFF),
)

/** The code so far: a blue tile for each number typed, a white one for the next, pale ones after; the mark sits over the next. */
@Composable
internal fun CodeTiles(code: String) {
    val said = str(R.string.py_code_x_of_6_numbers, code.length)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = said }) {
            val tile = (maxWidth - 8.dp * (TOTP_CODE_LENGTH - 1)) / TOTP_CODE_LENGTH
            val next = code.length.coerceAtMost(TOTP_CODE_LENGTH - 1)
            val markX by animateDpAsState((tile + 8.dp) * next + tile / 2 - 32.dp, label = "mfaCodeMark")
            Column {
                BrandMark(size = 64.dp, modifier = Modifier.offset { IntOffset(markX.roundToPx(), 0) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(TOTP_CODE_LENGTH) { i ->
                        CodeTile(code.getOrNull(i), current = i == code.length, blue = TILE_BLUES[i], width = tile)
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeTile(digit: Char?, current: Boolean, blue: Color, width: Dp) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .height(64.dp)
            .clip(shape)
            .then(
                when {
                    digit != null -> Modifier.background(lerp(blue, Color.White, TYPED_LIGHTEN))
                    current -> Modifier.background(Color.White).border(BorderStroke(3.dp, TILE_EDGE), shape)
                    else -> Modifier
                        .background(Color.White.copy(alpha = WAITING_TILE))
                        .border(BorderStroke(2.dp, Color.White.copy(alpha = WAITING_EDGE)), shape)
                },
            ),
    ) {
        if (digit != null) {
            Text(digit.toString(), color = Color.White, fontSize = 31.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
        } else {
            Box(Modifier.size(width = 16.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(TILE_INK.copy(alpha = DASH_ALPHA)))
        }
    }
}

/** "A new code comes in 9 s", with a small ring that empties as the time runs out. */
@Composable
private fun NextCodeLine() {
    var left by remember { mutableIntStateOf(secondsToNextCode()) }
    LaunchedEffect(Unit) {
        while (true) {
            left = secondsToNextCode()
            delay(MILLIS_PER_SECOND)
        }
    }
    val track = AppTheme.colors.strongLine
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Canvas(Modifier.size(20.dp)) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2f
            val box = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(track, 0f, FULL_TURN, useCenter = false, topLeft = Offset(inset, inset), size = box, style = stroke)
            drawArc(
                AMBER,
                startAngle = QUARTER_TURN_BACK,
                sweepAngle = FULL_TURN * left / TOTP_PERIOD_SECONDS,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = stroke,
            )
        }
        Text(str(R.string.px_a_new_code_comes_in_x_s, left), color = AppTheme.colors.secondaryLabel, fontSize = 14.5.sp)
    }
}

/** The number keys: 1 to 9, then Paste, 0 and delete. Always left to right. */
@Composable
private fun NumberKeys(keyHeight: Dp, enabled: Boolean, onDigit: (String) -> Unit, onPaste: () -> Unit, onDelete: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("p", "0", "x"))
    val ink = MaterialTheme.colorScheme.onBackground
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
                            modifier = Modifier.weight(1f),
                        ) {
                            when (key) {
                                "p" -> Text(str(R.string.px_code_paste), color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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

/** One key: the card's colour, with a thin edge and a 3 dp ledge under it. */
@Composable
internal fun NumberKey(
    height: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(17.dp)
    Box(
        modifier = modifier
            .height(height + 3.dp)
            .clip(shape)
            .background(AppTheme.colors.strongLine)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(bottom = 3.dp)
            .clip(shape)
            .background(AppTheme.colors.card)
            .border(BorderStroke(1.dp, AppTheme.colors.separator), shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
