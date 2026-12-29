package com.shahaabapps.watchdog.feature.auth

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.delay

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

/**
 * Two-step sign-in, shown after a correct password when the account has an
 * authenticator app: the six tiles on the sky, and the number keys on the sheet.
 * The sixth number sends the code.
 */
@Composable
internal fun MfaCodeScreen(state: AuthUiState, viewModel: AuthViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val code = state.mfaCode
    val type: (String) -> Unit = { typed ->
        val digits = typed.filter(Char::isDigit).take(TOTP_CODE_LENGTH)
        viewModel.onMfaCodeChange(digits)
        if (digits.length == TOTP_CODE_LENGTH) viewModel.submitMfa()
    }
    val dark = AppTheme.colors.dark
    // What the page says: asking, checking, or asking again after a wrong code.
    val wrong = state.errorMessage
    val title = when {
        wrong != null -> str(R.string.py_lets_try_again)
        state.isSubmitting -> str(R.string.py_checking_your_code)
        else -> str(R.string.px_enter_your_6_digit_code)
    }
    val under = wrong ?: if (state.isSubmitting) str(R.string.py_one_moment) else str(R.string.px_its_in_your_authenticator_app)
    BoxWithConstraints(modifier.fillMaxSize().background(authSkyBrush(dark))) {
        // The keys shrink on a short phone, as in the prototype: between 44 and 58 dp.
        val keyHeight = ((maxHeight - 560.dp) * 0.2f).coerceIn(44.dp, 58.dp)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f).authSky(dark)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(start = 22.dp, end = 22.dp, top = 60.dp, bottom = 24.dp),
                ) {
                    Text(
                        title,
                        style = OkType.sheetTitle.copy(fontSize = 28.sp, lineHeight = 31.sp),
                        color = Color.White,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        under,
                        color = if (wrong != null) Color(0xFFFFE0DA) else Color.White.copy(alpha = 0.92f),
                        fontSize = 16.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = if (wrong != null) FontWeight.SemiBold else FontWeight.Normal,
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
                    .background(AUTH_PAGE)
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 16.dp),
            ) {
                NextCodeLine()
                NumberKeys(
                    keyHeight = keyHeight,
                    enabled = !state.isSubmitting,
                    // After a wrong code the next number starts a new one.
                    onDigit = { if (code.length < TOTP_CODE_LENGTH) type(code + it) else if (state.errorMessage != null) type(it) },
                    onPaste = { clipboardText(context).takeIf { it.any(Char::isDigit) }?.let(type) },
                    onDelete = { viewModel.onMfaCodeChange(code.dropLast(1)) },
                )
                // Back (the round button on the sky) leaves this step for the sign-in page.
                QuietButton(str(R.string.px_use_a_backup_code)) { viewModel.toggleBackupCode() }
            }
        }
    }
}

/** The edge of the tile that takes the next number, and the ring that counts down: the prototype's own values. */
private val TILE_EDGE = Color(0xFF2468EE)
private val RING_ORANGE = Color(0xFFFF9A2E)
private val RING_STROKE = 3.3.dp

/** The six blues of the tiles, first to last. */
private val TILE_BLUES = listOf(
    Color(0xFF1B5BE0), Color(0xFF2468EE), Color(0xFF2F7BFF), Color(0xFF3F8BFF), Color(0xFF5A9DFF), Color(0xFF6FAEFF),
)

/** The code so far: a blue tile for each number typed, a white one for the next, pale ones after; the mark sits over the next. */
@Composable
private fun CodeTiles(code: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
            val tile = (maxWidth - 8.dp * (TOTP_CODE_LENGTH - 1)) / TOTP_CODE_LENGTH
            val next = code.length.coerceAtMost(TOTP_CODE_LENGTH - 1)
            val markX by animateDpAsState((tile + 8.dp) * next + tile / 2 - 32.dp, label = "codeMark")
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
                    digit != null -> Modifier.background(lerp(blue, Color.White, 0.16f))
                    current -> Modifier.background(Color.White).border(BorderStroke(3.dp, TILE_EDGE), shape)
                    else -> Modifier
                        .background(Color.White.copy(alpha = 0.72f))
                        .border(BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)), shape)
                },
            ),
    ) {
        if (digit != null) {
            Text(digit.toString(), color = Color.White, fontSize = 31.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
        } else {
            Box(Modifier.size(width = 16.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(INK_ON_PALE.copy(alpha = 0.28f)))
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
    val track = AUTH_LINE2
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
                sweepAngle = FULL_TURN * left / TOTP_PERIOD_SECONDS,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = stroke,
            )
        }
        Text(str(R.string.px_a_new_code_comes_in_x_s, left), color = LABEL, fontSize = 14.5.sp)
    }
}

/** The number keys: 1 to 9, then Paste, 0 and delete. Always left to right. */
@Composable
private fun NumberKeys(keyHeight: Dp, enabled: Boolean, onDigit: (String) -> Unit, onPaste: () -> Unit, onDelete: () -> Unit) {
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
                            modifier = Modifier.weight(1f),
                        ) {
                            when (key) {
                                "p" -> Text(
                                    str(R.string.px_code_paste),
                                    color = TITLE_INK,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                "x" -> Icon(
                                    Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = str(R.string.p_delete),
                                    tint = TITLE_INK,
                                    modifier = Modifier.size(26.dp),
                                )
                                else -> Text(key, color = TITLE_INK, fontSize = 25.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One key: white, with a thin edge and a 3 dp ledge under it. */
@Composable
private fun NumberKey(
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
            .background(AUTH_LINE2)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(bottom = 3.dp)
            .clip(shape)
            .background(AUTH_CARD)
            .border(BorderStroke(1.dp, AUTH_LINE), shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A quiet full-width button in the second text colour: "Use a backup code". */
@Composable
internal fun QuietButton(text: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(text, color = LABEL, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/**
 * Signing in with a backup code instead of the authenticator: the code on a
 * ticket of ten places, then what using it does.
 */
@Composable
internal fun ColumnScope.BackupCodeStep(state: AuthUiState, viewModel: AuthViewModel) {
    SheetTitle(str(R.string.px_type_one_of_your_ten_codes))
    Mut(str(R.string.px_each_code_works_once))
    CodeTicket(
        value = state.backupCode,
        onValueChange = viewModel::onBackupCodeChange,
        isError = state.errorMessage != null,
        label = str(R.string.p_backup_code),
    )
    state.errorMessage?.let { FieldError(it) }
    AuthNote(OkIcons.Key, Color(0xFFC77700), str(R.string.px_this_turns_two_step_sign_in_off))
    AuthButton(
        text = str(R.string.p_sign_in),
        enabled = !state.isSubmitting && mfaCodeReady(state.useBackupCode, state.backupCode, state.mfaCode),
        loading = state.isSubmitting,
        onClick = viewModel::submitMfa,
    )
    // Back (the round button on the sky) returns to the authenticator code.
}

/** Letters and numbers a backup code shows on the ticket: two groups of five. */
private const val TICKET_PLACES = 10
private const val TICKET_GROUP = 5

/** The backup code on a ticket: ten places with a line under each, torn in the middle. One hidden field takes the typing. */
@Composable
private fun CodeTicket(value: String, onValueChange: (String) -> Unit, isError: Boolean, label: String) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(18.dp)
    val shown = value.filter { it.isLetterOrDigit() }.take(TICKET_PLACES)
    val edge = when {
        isError -> BorderStroke(2.5.dp, Color(0xFFE0463A))
        focused -> BorderStroke(2.5.dp, NAVY)
        else -> BorderStroke(1.5.dp, AUTH_LINE2)
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
        ),
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics { contentDescription = label },
        decorationBox = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(shape)
                        .background(AUTH_CARD)
                        .border(edge, shape)
                        .padding(horizontal = 12.dp),
                ) {
                    repeat(TICKET_PLACES) { i ->
                        if (i == TICKET_GROUP) TicketTear()
                        val under = when {
                            i < shown.length -> NAVY
                            focused && i == shown.length -> AUTH_AMBER
                            else -> AUTH_LINE2
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .drawBehind {
                                    val y = size.height - 1.5.dp.toPx()
                                    drawLine(under, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
                                },
                        ) {
                            Text(
                                shown.getOrNull(i)?.toString().orEmpty(),
                                color = TITLE_INK,
                                fontSize = 22.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        },
    )
}

/** The dashed tear down the middle of the ticket. */
@Composable
private fun TicketTear() {
    val line = AUTH_LINE2
    Box(
        Modifier
            .width(12.dp)
            .height(78.dp)
            .drawBehind {
                drawLine(
                    line,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                )
            },
    )
}
