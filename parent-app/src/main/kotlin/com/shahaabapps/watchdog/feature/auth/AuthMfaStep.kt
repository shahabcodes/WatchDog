package com.shahaabapps.watchdog.feature.auth

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CodeRingState
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.components.PopEasing
import com.shahaabapps.core.ui.components.RisingLetters
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.components.shakeWhen
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.security.CodeTiles
import com.shahaabapps.watchdog.feature.security.KeyColors
import com.shahaabapps.watchdog.feature.security.NumberKey
import com.shahaabapps.watchdog.feature.security.PASTE_STEP_MS
import com.shahaabapps.watchdog.feature.security.hasTextToPaste
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

/** True while the app keeps the code page up after signing in, for its petals to circle the mark and spiral into it. */
internal val LocalCodeAccepted = staticCompositionLocalOf { false }

/**
 * Who has just signed in, while a signed-out page is still up to say so: their first name, empty when
 * it is not known yet. Null while nobody is signed in.
 */
internal val LocalSignedInAs = staticCompositionLocalOf<String?> { null }

/** What the signed-out pages tell the app of a sign-in that is under way, so it keeps them up a moment once it is done. */
internal object SignInCode {
    /** The code page is up with a code being checked, or one just taken. */
    @Volatile
    var inFlight = false

    /** The sign-in page is up and its password was taken, with no code to ask for. */
    @Volatile
    var passwordTaken = false

    /** The ring of the code page: the app keeps the page up until a right code has spiralled all the way in. */
    val ring = CodeRingState()
}

/**
 * Two-step sign-in, shown after a correct password when the account has an
 * authenticator app: the six tiles on the sky, and the number keys on the sheet.
 * The sixth number sends the code.
 */
@Composable
internal fun MfaCodeScreen(state: AuthUiState, viewModel: AuthViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val still = rememberReducedMotion()
    val canPaste = remember { hasTextToPaste(context) }
    // The app forgets the code the moment it is taken: the page keeps its six numbers for the tiles' last flight.
    var whole by remember { mutableStateOf("") }
    if (state.mfaCode.length == TOTP_CODE_LENGTH) whole = state.mfaCode
    // The code was right: the petals circle, then spiral into the mark, before the app opens.
    val good = LocalCodeAccepted.current || state.signedIn
    val code = if (good) whole else state.mfaCode
    val type: (String) -> Unit = { typed ->
        val digits = typed.filter(Char::isDigit).take(TOTP_CODE_LENGTH)
        viewModel.onMfaCodeChange(digits)
        if (digits.length == TOTP_CODE_LENGTH) viewModel.submitMfa()
    }
    val dark = AppTheme.colors.dark
    // What the page says: asking, checking, or asking again after a wrong code.
    val wrong = state.errorMessage
    val checking = state.isSubmitting || good
    val ring = SignInCode.ring
    SideEffect { SignInCode.inFlight = good || (state.isSubmitting && code.length == TOTP_CODE_LENGTH) }
    DisposableEffect(Unit) { onDispose { SignInCode.inFlight = false } }
    // The welcome comes as the petals start in; at once when nothing flies.
    val welcomed = good && (still || ring.closing)
    val name = LocalSignedInAs.current
    val title = when {
        wrong != null -> str(R.string.py_lets_try_again)
        welcomed && !name.isNullOrBlank() -> str(R.string.qh_welcome_back_x, name)
        welcomed -> str(R.string.p_welcome_back)
        checking -> str(R.string.py_checking_your_code)
        else -> str(R.string.px_enter_your_6_digit_code)
    }
    val under = wrong ?: when {
        welcomed -> str(R.string.qh_your_family_is_right_here)
        checking -> str(R.string.py_one_moment)
        else -> str(R.string.px_its_in_your_authenticator_app)
    }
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
                    RisingPage(page = Unit) {
                        RisingLetters(
                            title,
                            style = OkType.sheetTitle.copy(fontSize = 28.sp, lineHeight = 31.sp),
                            color = Color.White,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    // The line under the title rises in again each time it says something new.
                    RisingPage(page = under) {
                        Text(
                            under,
                            color = if (wrong != null) Color(0xFFFFE0DA) else Color.White.copy(alpha = 0.92f),
                            fontSize = 16.5.sp,
                            lineHeight = 22.sp,
                            fontWeight = if (wrong != null) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(top = 4.dp).rise(),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    CodeTiles(code, wrong = wrong != null, good = good, checking = state.isSubmitting, ring = ring)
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
                    enabled = !checking,
                    // After a wrong code the next number starts a new one.
                    onDigit = { if (code.length < TOTP_CODE_LENGTH) type(code + it) else if (state.errorMessage != null) type(it) },
                    offerPaste = code.isEmpty() && !checking && canPaste,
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
                    onDelete = {
                        val emptied = wrong != null && code.length == TOTP_CODE_LENGTH
                        viewModel.onMfaCodeChange(if (emptied) "" else code.dropLast(1))
                    },
                )
                // Back (the round button on the sky) leaves this step for the sign-in page.
                QuietButton(str(R.string.px_use_a_backup_code)) { viewModel.toggleBackupCode() }
            }
        }
    }
}

/** The ring that counts down: the prototype's own values. */
private val RING_ORANGE = Color(0xFFFF9A2E)
private val RING_STROKE = 3.3.dp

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
private fun NumberKeys(
    keyHeight: Dp,
    enabled: Boolean,
    offerPaste: Boolean,
    onDigit: (String) -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = KeyColors(AUTH_LINE2, AUTH_CARD, AUTH_LINE)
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
                            pulse = key == "p" && offerPaste,
                            colors = colors,
                        ) {
                            when (key) {
                                "p" -> Text(
                                    str(R.string.px_code_paste),
                                    color = if (offerPaste) Color.White else TITLE_INK,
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
private const val TICKET_POP_MS = 300
private const val TICKET_POP_FROM = 0.8f

/** The backup code on a ticket: ten places with a line under each, torn in the middle. One hidden field takes the typing. */
@Composable
private fun CodeTicket(value: String, onValueChange: (String) -> Unit, isError: Boolean, label: String) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(18.dp)
    val shown = value.filter { it.isLetterOrDigit() }.take(TICKET_PLACES)
    val still = rememberReducedMotion()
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
                        .shakeWhen(isError)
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
                            // Each character pops as it is typed.
                            val typed = shown.getOrNull(i)
                            val pop = remember { Animatable(1f) }
                            LaunchedEffect(typed) {
                                if (typed != null && !still) {
                                    pop.snapTo(TICKET_POP_FROM)
                                    pop.animateTo(1f, tween(TICKET_POP_MS, easing = PopEasing))
                                }
                            }
                            Text(
                                typed?.toString().orEmpty(),
                                color = TITLE_INK,
                                fontSize = 22.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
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
