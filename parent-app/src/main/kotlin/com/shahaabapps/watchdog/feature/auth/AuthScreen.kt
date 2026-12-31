package com.shahaabapps.watchdog.feature.auth

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.OkToastHost
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.lingering
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.launch

/**
 * Signed-out flow: the Welcome landing screen first, then the sign in / sign up
 * / reset form. Welcome is the entry; the form's back button returns to it.
 * With [opening] it follows the opening page: the sky comes down from the whole screen.
 */
@Composable
fun AuthFlow(
    opening: Boolean = false,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    var showWelcome by rememberSaveable { mutableStateOf(true) }
    LighthouseType {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sky = remember { SkyMemory(if (opening) maxHeight else null) }
            CompositionLocalProvider(LocalSkyMemory provides sky) {
                StagePage(page = if (showWelcome) 0 else 1) { page ->
                    if (page == 0) {
                        RisingPage(page) {
                            WelcomeScreen(
                                onCreateAccount = { viewModel.setMode(AuthMode.SIGN_UP); showWelcome = false },
                                onSignIn = { viewModel.setMode(AuthMode.SIGN_IN); showWelcome = false },
                            )
                        }
                    } else {
                        AuthScreen(onBack = { showWelcome = true }, systemBack = true, viewModel = viewModel)
                    }
                }
            }
            // "Sent again": said at the top of these pages, clear of the sheet.
            OkToastHost(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = TOAST_FROM_TOP))
        }
    }
}

private val TOAST_FROM_TOP = 58.dp

/** How tall the sky is above each sheet, status bar included. */
private val SKY = 246.dp
private val SKY_SIGN_UP = 272.dp
internal val SKY_FORGOT = 340.dp

@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    systemBack: Boolean = false,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var agreed by remember { mutableStateOf(false) }
    // Creating an account is three short steps over the same form: e-mail, password, agree.
    var step by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.mode) { if (!state.isSignUp && !state.signedIn) step = 0 }
    // The mark looks at what is typed, shuts its eyes for a hidden password and shakes its head at a mistake.
    val mood = remember { MarkMood() }
    LaunchedEffect(state.errorMessage) { if (state.errorMessage != null) mood.shake() }

    // "Send it again" clears the note for a moment; stay on "Check your inbox" while it sends.
    var sentBefore by remember { mutableStateOf(false) }
    val forgotSent = state.isForgot && (state.infoMessage != null || (sentBefore && state.isSubmitting))
    LaunchedEffect(forgotSent) { sentBefore = forgotSent }

    // Back goes one page back, as in the design: code -> sign in, backup code -> code, inbox -> sign in.
    val back: () -> Unit = {
        when {
            state.mfaRequired && state.useBackupCode -> viewModel.toggleBackupCode()
            state.mfaRequired -> viewModel.cancelMfa()
            forgotSent -> viewModel.setMode(AuthMode.SIGN_IN)
            state.isForgot -> { viewModel.setMode(AuthMode.SIGN_IN); onBack() }
            state.isSignUp && step > 0 -> step -= 1
            else -> onBack()
        }
    }

    // The phone's own Back does what the round button does, instead of leaving the app.
    BackHandler(enabled = systemBack, onBack = back)

    // Each page by its depth.
    val target = when {
        state.mfaRequired && !state.useBackupCode -> PAGE_CODE
        state.mfaRequired -> PAGE_BACKUP
        forgotSent -> PAGE_INBOX
        state.isSignUp -> PAGE_SIGN_UP
        else -> PAGE_SIGN_IN
    }
    // Signed in, the page stays the one that did it until the app opens: its button ticked, its code circling the mark.
    val stays = remember { intArrayOf(target) }
    if (!state.signedIn) stays[0] = target
    // A password that was taken shows its tick on the button, and the mark flies off, before the code page comes.
    // A right code keeps its own page up too, while its petals circle the mark and spiral into it.
    val page = lingering(stays[0], PASSWORD_TICK_MS) { from, to -> from == PAGE_SIGN_IN && to == PAGE_CODE }
    // What the page sent was taken: the mark lifts off.
    val taken = state.signedIn || (state.mfaRequired && page == PAGE_SIGN_IN)
    StagePage(page, modifier) { shown ->
        when (shown) {
            // Two-step sign-in: shown after a correct password when the account has an authenticator app.
            PAGE_CODE -> MfaCodeScreen(state, viewModel, onBack = back)
            PAGE_BACKUP -> AuthStage(
                SKY,
                back,
                typingSky = { TypingMark(eyesClosed = false, sheetOverlap = SHEET_OVERLAP, mood = mood) },
                sky = { StageMark(mood, lifting = taken) },
            ) {
                BackupCodeStep(state, viewModel, mood)
            }
            PAGE_INBOX -> AuthStage(SKY_FORGOT, back, centered = true, sky = { Envelope(again = state.isSubmitting) }) {
                ForgotSent(email = state.email, sending = state.isSubmitting, sent = state.infoMessage != null, onAgain = viewModel::submit)
            }
            PAGE_SIGN_UP -> AuthStage(
                SKY_SIGN_UP,
                back,
                part = step,
                sky = { StepWire(step, Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp), lifting = taken) },
            ) {
                SignUpStep(state, viewModel, step, agreed, onAgreed = { agreed = it }, onStep = { step = it })
            }
            else -> AuthStage(
                SKY,
                back,
                // With the keyboard up the sky is a strip: the mark stays on it, small, so its closed eyes are still seen.
                typingSky = { TypingMark(eyesClosed = false, sheetOverlap = SHEET_OVERLAP, mood = mood) },
                sky = { StageMark(mood, lifting = taken) },
            ) {
                SignInForm(state, viewModel, mood)
            }
        }
    }
}

/**
 * How long a page stays once what it sent was taken: its button shows the tick, the mark waits a
 * moment and flies off, and the next page comes when it is most of the way gone.
 */
internal const val PASSWORD_TICK_MS = 950

private const val PAGE_SIGN_IN = 1
private const val PAGE_SIGN_UP = 2
private const val PAGE_INBOX = 3
private const val PAGE_CODE = 4
private const val PAGE_BACKUP = 5

/** Tells the app that this page's word was taken ([taken]), so it keeps the page up for the tick; forgotten when the page goes. */
@Composable
internal fun TellsItWasTaken(taken: Boolean) {
    SideEffect { SignInCode.passwordTaken = taken }
    DisposableEffect(Unit) { onDispose { SignInCode.passwordTaken = false } }
}

/**
 * Sign in. "Forgot password?" sends the reset link to the e-mail already typed
 * here, as in the design: there is no page of its own to ask for it again. While
 * it sends the link reads "Sending a link"; if it fails the reason is said under
 * the e-mail. The button can always be pressed: what is missing is then said under its field.
 */
@Composable
private fun ColumnScope.SignInForm(state: AuthUiState, viewModel: AuthViewModel, mood: MarkMood) {
    val forgot = state.isForgot
    // The address was left, or sent, while it does not read as one; or the password is too short to be anyone's.
    var emailChecked by remember { mutableStateOf(false) }
    var passwordChecked by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    // The password was taken: the code page is next, or the app itself.
    val taken = state.mfaRequired || state.signedIn
    TellsItWasTaken(state.signedIn)
    // Signed out of an account this phone was signed in to: it says what that costs. Not on a new install.
    val context = LocalContext.current
    if (remember { SignedOutNote.shows(context) }) {
        AuthNote(OkIcons.Bell, SIGNED_OUT_BELL, str(R.string.qh_you_are_signed_out_this_phone_gets_no_alerts))
    }
    SheetTitle(str(R.string.p_welcome_back))
    Mut(str(R.string.p_sign_in_to_check_in_on_your_family))
    var emailFocused by remember { mutableStateOf(false) }
    var hiding by remember { mutableStateOf(false) }
    var peeking by remember { mutableStateOf(false) }
    MarkWatches(mood, emailFocused, state.email.length, hiding, peeking)
    EmailField(
        state,
        onChange = {
            emailChecked = false
            mood.nudge()
            viewModel.onEmailChange(it)
        },
        error = if (forgot) state.errorMessage else null,
        checked = emailChecked,
        again = asked,
        onFocus = { focused ->
            emailFocused = focused
            // Leaving an address that does not read as one says so.
            if (!focused && state.emailInvalid) emailChecked = true
        },
    )
    // The app forgets the password the moment it is taken: the field keeps as many dots while the tick shows.
    var dots by remember { mutableIntStateOf(0) }
    if (!state.signedIn) dots = state.password.length
    val wrongPassword = (!forgot && state.errorMessage != null) || passwordChecked
    val busy = state.isSubmitting || taken
    val signIn: () -> Unit = {
        asked++
        when {
            state.email.isEmpty() || state.emailInvalid -> {
                emailChecked = true
                mood.shake()
            }
            // What sign-in itself needs, also after a reset link could not be sent: nothing shorter is sent.
            !state.copy(mode = AuthMode.SIGN_IN).canSubmit -> {
                passwordChecked = true
                mood.shake()
            }
            else -> {
                if (forgot) viewModel.setMode(AuthMode.SIGN_IN)
                viewModel.submit()
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.rise()) {
        FieldLabel(str(R.string.p_password))
        LhPasswordField(
            value = if (state.signedIn) DOT.repeat(dots) else state.password,
            onValueChange = {
                if (!state.signedIn) {
                    passwordChecked = false
                    viewModel.onPasswordChange(it)
                }
            },
            isError = wrongPassword,
            again = asked,
            onHiding = { hiding = it },
            onPeeking = { peeking = it },
            onDone = { if (!busy) signIn() },
        )
        if (!forgot) state.errorMessage?.let { FieldError(it) }
        if (passwordChecked) FieldError(str(R.string.p_your_password_is_incorrect))
    }
    val sendingLink = forgot && state.isSubmitting
    AuthLink(
        if (sendingLink) str(R.string.py_sending_a_link) else str(R.string.p_forgot_password),
        onClick = {
            if (state.email.isEmpty() || state.emailInvalid) {
                emailChecked = true
                asked++
            } else if (!state.isSubmitting) {
                viewModel.setMode(AuthMode.FORGOT)
                viewModel.submit()
            }
        },
        modifier = Modifier.rise().align(Alignment.End).offset(y = (-6).dp),
    )
    AuthButton(
        text = str(R.string.p_sign_in),
        enabled = !sendingLink,
        loading = (state.isSubmitting && !forgot) || taken,
        onClick = signIn,
        done = taken,
    )
    AuthLinkLine(str(R.string.px_auth_new_here), str(R.string.p_create_an_account)) { viewModel.setMode(AuthMode.SIGN_UP) }
}

/** What stands in for each character of a password that the app has already forgotten. */
internal const val DOT = "\u2022"

/**
 * Keeps the mark's [mood] in step with the form: it follows the e-mail as it is typed, shuts its
 * eyes for a hidden password, peeks at a shown one, and rests when nothing has the keyboard.
 */
@Composable
private fun MarkWatches(mood: MarkMood, emailFocused: Boolean, typed: Int, hiding: Boolean, peeking: Boolean) {
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    LaunchedEffect(emailFocused, typed, hiding, peeking, side) {
        when {
            hiding -> mood.password(hidden = true)
            peeking -> mood.password(hidden = false)
            emailFocused -> mood.follow(typed, side)
            else -> mood.rest()
        }
    }
}

/** The bell of the note that says this phone is signed out. */
private val SIGNED_OUT_BELL = Color(0xFFE0463A)

/**
 * The e-mail field with its name, the tick once it reads as an address, and what is wrong with it.
 * It only says an address is wrong once it was [checked]: left, or sent. [again] shakes it once more.
 */
@Composable
private fun EmailField(
    state: AuthUiState,
    onChange: (String) -> Unit,
    error: String?,
    checked: Boolean,
    again: Any? = null,
    onFocus: ((Boolean) -> Unit)? = null,
    onDone: (() -> Unit)? = null,
) {
    val wrong = checked && (state.emailInvalid || state.email.isEmpty())
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.rise().padding(top = 4.dp)) {
        FieldLabel(str(R.string.p_email))
        LhField(
            value = state.email,
            onValueChange = onChange,
            placeholder = "you@example.com",
            keyboardType = KeyboardType.Email,
            isError = wrong || error != null,
            onFocus = onFocus,
            trailing = { FieldTick(state.email.isNotEmpty() && !state.emailInvalid) },
            again = again,
            onDone = onDone,
        )
        if (wrong) FieldError(str(R.string.py_that_email_doesnt_look_right))
        error?.let { FieldError(it) }
    }
}

/** Creating an account, one step at a time. The account is only made by the last button. */
@Composable
private fun ColumnScope.SignUpStep(
    state: AuthUiState,
    viewModel: AuthViewModel,
    step: Int,
    agreed: Boolean,
    onAgreed: (Boolean) -> Unit,
    onStep: (Int) -> Unit,
) {
    when (step) {
        0 -> SignUpEmail(state, viewModel, onNext = { onStep(1) })
        1 -> SignUpPassword(state, viewModel, onNext = { onStep(SIGN_UP_STEPS - 1) })
        else -> {
            val says = str(R.string.p_im_the_parent_or_guardian_and)
            TellsItWasTaken(state.signedIn)
            SheetTitle(str(R.string.px_sign_here))
            // "Terms" and "Privacy Policy" are plain words: the app has no page or address for them yet.
            Mut(says)
            SignBox(signed = agreed, says = says, onChange = onAgreed)
            state.errorMessage?.let { FieldError(it) }
            AuthButton(
                text = str(R.string.p_create_account),
                enabled = state.canSubmit && agreed,
                loading = state.isSubmitting || state.signedIn,
                onClick = viewModel::submit,
                done = state.signedIn,
            )
        }
    }
}

/** Step 1: the e-mail. "Next" can always be pressed; an address that does not read as one is then said to be wrong. */
@Composable
private fun ColumnScope.SignUpEmail(state: AuthUiState, viewModel: AuthViewModel, onNext: () -> Unit) {
    var checked by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    val next: () -> Unit = {
        if (state.email.isEmpty() || state.emailInvalid) {
            checked = true
            asked++
        } else {
            onNext()
        }
    }
    SheetTitle(str(R.string.px_what_is_your_email))
    Mut(str(R.string.p_one_account_per_parent_your))
    EmailField(
        state,
        onChange = {
            checked = false
            viewModel.onEmailChange(it)
        },
        error = null,
        checked = checked,
        again = asked,
        onDone = next,
    )
    AuthButton(
        text = str(com.shahaabapps.core.ui.R.string.ui_next),
        enabled = true,
        loading = false,
        onClick = next,
        tall = false,
    )
    AuthLinkLine(str(R.string.p_already_have_an_account), str(R.string.p_sign_in)) { viewModel.setMode(AuthMode.SIGN_IN) }
}

/**
 * Step 2: the password, twice. "Next" can always be pressed; what the password still needs, or that
 * the two differ, is then said under its field and goes at the next key. The rule itself is unchanged.
 */
@Composable
private fun ColumnScope.SignUpPassword(state: AuthUiState, viewModel: AuthViewModel, onNext: () -> Unit) {
    var checked by remember { mutableStateOf(false) }
    var matchChecked by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    val problem = PasswordRule.problem(state.password)
    val differs = state.confirmPassword != state.password
    val next: () -> Unit = {
        asked++
        when {
            problem != null -> checked = true
            differs -> matchChecked = true
            else -> onNext()
        }
    }
    SheetTitle(str(R.string.px_make_a_password))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(str(R.string.p_password))
        LhPasswordField(
            value = state.password,
            onValueChange = {
                checked = false
                viewModel.onPasswordChange(it)
            },
            isError = checked && problem != null,
            again = asked,
        )
        if (checked && problem != null) FieldError(problem)
    }
    PasswordRules(state.password)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(str(R.string.px_password_again))
        LhPasswordField(
            value = state.confirmPassword,
            onValueChange = {
                matchChecked = false
                viewModel.onConfirmPasswordChange(it)
            },
            isError = matchChecked && differs,
            matches = state.confirmPassword.isNotEmpty() && !differs,
            again = asked,
            onDone = next,
        )
        if (matchChecked && differs) FieldError(str(R.string.p_passwords_dont_match))
    }
    AuthButton(
        text = str(com.shahaabapps.core.ui.R.string.ui_next),
        enabled = true,
        loading = false,
        onClick = next,
        tall = false,
    )
}

/** "Check your inbox", after a reset link was asked for. Sending it again says "Sent again" once it has gone. */
@Composable
internal fun ColumnScope.ForgotSent(email: String, sending: Boolean, sent: Boolean, onAgain: () -> Unit) {
    val context = LocalContext.current
    var again by remember { mutableStateOf(false) }
    LaunchedEffect(sending, sent) {
        if (again && !sending && sent) {
            again = false
            OkToasts.show(str(R.string.qi_sent_again))
        }
    }
    SheetTitle(str(R.string.p_check_your_inbox), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Mut(str(R.string.py_we_sent_a_link_to_x, email), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    AuthButton(
        text = str(R.string.px_reset_open_email),
        enabled = true,
        loading = false,
        onClick = {
            // The phone's own e-mail app; nothing happens if it has none.
            runCatching {
                context.startActivity(
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
        tall = false,
    )
    AuthButton(
        text = str(R.string.px_reset_send_it_again),
        enabled = !sending,
        loading = sending,
        onClick = {
            again = true
            onAgain()
        },
        tall = false,
        soft = true,
    )
}

/** The envelope is 84 tall for every 120 wide. */
private const val ENVELOPE_SHAPE = 0.7f

/** The envelope's flight: how long, when it first touches down, and how the flap then closes. */
private const val FLIGHT_MS = 1150
private const val FLAP_MS = 500
private const val FLAP_WAIT_MS = 1250
private const val FLAP_FROM = 0.2f
private val FLIGHT_EASING = CubicBezierEasing(0.35f, 0f, 0.6f, 1f)

/**
 * The envelope on the sky: white, with a lilac flap and a small amber seal. It flies in from the
 * top corner, lands with a small bounce and its flap closes; it flies in again when the link is sent again.
 */
@Composable
internal fun BoxScope.Envelope(again: Boolean = false, wide: Dp = 172.dp, up: Dp = 52.dp) {
    val still = rememberReducedMotion()
    val flight = remember { Animatable(if (still) 1f else 0f) }
    val flap = remember { Animatable(if (still) 1f else FLAP_FROM) }
    LaunchedEffect(again) {
        if (still || again) return@LaunchedEffect
        flight.snapTo(0f)
        flap.snapTo(FLAP_FROM)
        launch { flight.animateTo(1f, tween(FLIGHT_MS, easing = FLIGHT_EASING)) }
        flap.animateTo(1f, tween(FLAP_MS, delayMillis = FLAP_WAIT_MS, easing = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)))
    }
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    Canvas(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = up)
            .size(width = wide, height = wide * ENVELOPE_SHAPE)
            .graphicsLayer {
                val at = envelopeAt(flight.value)
                translationX = at.x.dp.toPx() * side
                translationY = at.y.dp.toPx()
                rotationZ = at.turn
            },
    ) {
        // Drawn in the prototype's box: 120 wide, 84 tall.
        val k = size.width / 120f
        fun shape(vararg points: Float) = Path().apply {
            moveTo(points[0] * k, points[1] * k)
            for (i in 2 until points.size step 2) lineTo(points[i] * k, points[i + 1] * k)
            close()
        }
        drawRect(Color.White, topLeft = Offset(4f * k, 6f * k), size = Size(112f * k, 72f * k))
        drawPath(shape(4f, 78f, 48f, 40f, 72f, 40f, 116f, 78f), Color(0xFFE4E0FA))
        // The flap hangs from the top edge and closes down onto the seal.
        scale(1f, flap.value, pivot = Offset(60f * k, 6f * k)) {
            drawPath(shape(4f, 6f, 60f, 50f, 116f, 6f), Color(0xFFCFC9EC))
        }
        drawPath(shape(60f, 38f, 69f, 47f, 60f, 56f, 51f, 47f), AUTH_AMBER)
    }
}

/** Where the envelope is on its way in: across, down and turned. */
private class Flight(val x: Float, val y: Float, val turn: Float)

/** The prototype's path: from the top corner, over an arc, down, a small bounce, still. */
private val FLIGHT_PATH = listOf(
    0f to Flight(-250f, -150f, -14f),
    0.46f to Flight(0f, -128f, 4f),
    0.72f to Flight(0f, 0f, 0f),
    0.84f to Flight(0f, -15f, -2f),
    1f to Flight(0f, 0f, 0f),
)

private fun envelopeAt(t: Float): Flight {
    val next = FLIGHT_PATH.indexOfFirst { it.first >= t }.coerceAtLeast(1)
    val (t0, a) = FLIGHT_PATH[next - 1]
    val (t1, b) = FLIGHT_PATH[next]
    val f = ((t - t0) / (t1 - t0)).coerceIn(0f, 1f)
    return Flight(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, a.turn + (b.turn - a.turn) * f)
}
