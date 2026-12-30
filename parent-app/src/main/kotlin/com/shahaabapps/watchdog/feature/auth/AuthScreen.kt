package com.shahaabapps.watchdog.feature.auth

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.components.RiseEasing
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.lingering
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Signed-out flow: the Welcome landing screen first, then the sign in / sign up
 * / reset form. Welcome is the entry; the form's back button returns to it.
 */
@Composable
fun AuthFlow(
    viewModel: AuthViewModel = hiltViewModel(),
) {
    var showWelcome by rememberSaveable { mutableStateOf(true) }
    LighthouseType {
        PageSlide(page = if (showWelcome) 0 else 1) { page ->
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
}

private const val PAGE_MS = 340

/** How far the page underneath slips aside, as a share of its width, and how much it dims. */
private const val PAGE_SLIP = 0.28f
private const val PAGE_DIM = 0.75f
private val PAGE_EASING = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)

/**
 * One signed-out page giving way to the next: a deeper page slides in over the one it covers,
 * which slips aside and dims; going back runs it the other way. [page] grows with depth.
 */
@Composable
internal fun PageSlide(page: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    if (rememberReducedMotion()) {
        Box(modifier) { content(page) }
        return
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val side = if (rtl) -1 else 1
    AnimatedContent(
        targetState = page,
        modifier = modifier,
        transitionSpec = {
            val move = tween<IntOffset>(PAGE_MS, easing = PAGE_EASING)
            val fade = tween<Float>(PAGE_MS, easing = PAGE_EASING)
            if (targetState > initialState) {
                (slideInHorizontally(move) { it * side } togetherWith
                    slideOutHorizontally(move) { (-it * PAGE_SLIP * side).toInt() } + fadeOut(fade, targetAlpha = PAGE_DIM))
                    .apply { targetContentZIndex = 1f }
            } else {
                (slideInHorizontally(move) { (-it * PAGE_SLIP * side).toInt() } + fadeIn(fade, initialAlpha = PAGE_DIM) togetherWith
                    slideOutHorizontally(move) { it * side })
                    .apply { targetContentZIndex = -1f }
            }
        },
        label = "authPage",
        content = { content(it) },
    )
}

/** How tall the sky is above each sheet, status bar included. */
private val SKY = 246.dp
private val SKY_SIGN_UP = 272.dp
private val SKY_FORGOT = 340.dp

/** The sky while the keyboard is up, under the status bar: just room for the back button above the sheet's edge. */
private val SKY_TYPING = 88.dp

/** How far the sheet rides up over the sky. */
private val SHEET_OVERLAP = 26.dp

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
    // The mark closes its eyes while a hidden password is typed.
    var hiding by remember { mutableStateOf(false) }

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

    // Each page by its depth, so the slide knows which way it goes.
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
    // A password that was taken shows its tick on the button before the code page slides in.
    val lingered = lingering(stays[0], PASSWORD_TICK_MS) { from, to -> from == PAGE_SIGN_IN && to == PAGE_CODE }
    // A right code keeps its page up while its petals circle the mark and spiral into it: the app says for how long.
    val page = if (LocalCodeAccepted.current) PAGE_CODE else lingered
    PageSlide(page, modifier) { shown ->
        when (shown) {
            // Two-step sign-in: shown after a correct password when the account has an authenticator app.
            PAGE_CODE -> MfaCodeScreen(state, viewModel, onBack = back)
            PAGE_BACKUP -> AuthStage(SKY, back, sky = { StageMark() }) { BackupCodeStep(state, viewModel) }
            PAGE_INBOX -> AuthStage(SKY_FORGOT, back, centered = true, sky = { Envelope(again = state.isSubmitting) }) {
                ForgotSent(email = state.email, sending = state.isSubmitting, onAgain = viewModel::submit)
            }
            PAGE_SIGN_UP -> AuthStage(
                SKY_SIGN_UP,
                back,
                part = step,
                sky = { StepWire(step, Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp)) },
            ) {
                SignUpStep(state, viewModel, step, agreed, onAgreed = { agreed = it }, onStep = { step = it })
            }
            else -> AuthStage(
                SKY,
                back,
                // With the keyboard up the sky is a strip: the mark stays on it, small, so its closed eyes are still seen.
                typingSky = { TypingMark(eyesClosed = hiding, sheetOverlap = SHEET_OVERLAP) },
                sky = { StageMark(eyesClosed = hiding) },
            ) {
                SignInForm(state, viewModel, onHiding = { hiding = it })
            }
        }
    }
}

/** How long the sign-in button shows its tick, once the password was taken, before the page goes on. */
internal const val PASSWORD_TICK_MS = 350

private const val PAGE_SIGN_IN = 1
private const val PAGE_SIGN_UP = 2
private const val PAGE_INBOX = 3
private const val PAGE_CODE = 4
private const val PAGE_BACKUP = 5

/**
 * A signed-out page: the sky with a round back button and whatever sits on it,
 * and the sheet that rides up over its bottom edge. The sky folds away while
 * the keyboard is up so the form has room; [typingSky] is what stays on the strip that is left.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthStage(
    skyHeight: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    part: Int = 0,
    typingSky: (@Composable BoxScope.() -> Unit)? = null,
    sky: @Composable BoxScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    val typing = WindowInsets.isImeVisible
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val tall by animateDpAsState(if (typing) statusBar + SKY_TYPING else skyHeight, label = "authSky")
    Box(modifier.fillMaxSize().background(AUTH_PAGE).imePadding()) {
        Box(Modifier.fillMaxWidth().height(tall).authSky(AppTheme.colors.dark)) {
            if (!typing) sky() else typingSky?.invoke(this)
            OkSkyBack(onBack, Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp))
        }
        // Each part of the sheet rises in turn when the page opens; a later step of the same page slides in from the side.
        val slid = remember { Animatable(0f) }
        var partShown by remember { mutableIntStateOf(part) }
        val still = rememberReducedMotion()
        LaunchedEffect(part) {
            if (part == partShown || still) return@LaunchedEffect
            val from = if (part > partShown) 1f else -1f
            partShown = part
            slid.snapTo(from)
            slid.animateTo(0f, tween(STEP_SLIDE_MS, easing = RiseEasing))
        }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        RisingPage(page = Unit) {
            Column(
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(13.dp),
                modifier = Modifier
                    .padding(top = tall - SHEET_OVERLAP)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(AUTH_PAGE)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 26.dp)
                    .graphicsLayer {
                        translationX = slid.value * STEP_SLIDE.toPx() * if (rtl) -1 else 1
                        alpha = 1f - abs(slid.value)
                    },
                content = sheet,
            )
        }
    }
}

private const val STEP_SLIDE_MS = 500
private val STEP_SLIDE = 70.dp

/** The mark fades in a moment after its page opens. */
private const val MARK_FADE_MS = 240
private const val MARK_FADE_WAIT_MS = 460

/** The mark on the sky, a little left of the middle, clear of the sheet's top edge. */
@Composable
private fun BoxScope.StageMark(eyesClosed: Boolean = false) {
    val seen = remember { Animatable(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(Unit) {
        if (still) seen.snapTo(1f) else seen.animateTo(1f, tween(MARK_FADE_MS, delayMillis = MARK_FADE_WAIT_MS))
    }
    BrandMark(
        size = 126.dp,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .offset(x = (-5).dp)
            .padding(bottom = 36.dp)
            .graphicsLayer { alpha = seen.value },
        eyesClosed = eyesClosed,
    )
}

/**
 * Sign in. "Forgot password?" sends the reset link to the e-mail already typed
 * here, as in the design: there is no page of its own to ask for it again. While
 * it sends the link reads "Sending a link"; if it fails the reason is said under
 * the e-mail.
 */
@Composable
private fun ColumnScope.SignInForm(state: AuthUiState, viewModel: AuthViewModel, onHiding: (Boolean) -> Unit) {
    val forgot = state.isForgot
    // "Forgot password?" was tapped before an e-mail was typed.
    var needEmail by remember { mutableStateOf(false) }
    // The password was taken: the code page is next, or the app itself.
    val taken = state.mfaRequired || state.signedIn
    SideEffect { SignInCode.passwordTaken = state.signedIn }
    DisposableEffect(Unit) { onDispose { SignInCode.passwordTaken = false } }
    // Signed out of an account this phone was signed in to: it says what that costs. Not on a new install.
    val context = LocalContext.current
    if (remember { SignedOutNote.shows(context) }) {
        AuthNote(OkIcons.Bell, SIGNED_OUT_BELL, str(R.string.qh_you_are_signed_out_this_phone_gets_no_alerts))
    }
    SheetTitle(str(R.string.p_welcome_back))
    Mut(str(R.string.p_sign_in_to_check_in_on_your_family))
    EmailField(state, viewModel, error = if (forgot) state.errorMessage else null, required = needEmail)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.rise()) {
        FieldLabel(str(R.string.p_password))
        LhPasswordField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            isError = !forgot && state.errorMessage != null,
            onHiding = onHiding,
        )
        if (!forgot) state.errorMessage?.let { FieldError(it) }
    }
    val sendingLink = forgot && state.isSubmitting
    AuthLink(
        if (sendingLink) str(R.string.py_sending_a_link) else str(R.string.p_forgot_password),
        onClick = {
            if (state.email.isEmpty() || state.emailInvalid) {
                needEmail = true
            } else if (!state.isSubmitting) {
                viewModel.setMode(AuthMode.FORGOT)
                viewModel.submit()
            }
        },
        modifier = Modifier.rise().align(Alignment.End).offset(y = (-6).dp),
    )
    AuthButton(
        text = str(R.string.p_sign_in),
        // What sign-in itself needs, also after a reset link could not be sent.
        enabled = state.copy(mode = AuthMode.SIGN_IN).canSubmit,
        loading = (state.isSubmitting && !forgot) || taken,
        onClick = {
            if (forgot) viewModel.setMode(AuthMode.SIGN_IN)
            viewModel.submit()
        },
        done = taken,
    )
    AuthLinkLine(str(R.string.px_auth_new_here), str(R.string.p_create_an_account)) { viewModel.setMode(AuthMode.SIGN_UP) }
}

/** The bell of the note that says this phone is signed out. */
private val SIGNED_OUT_BELL = Color(0xFFE0463A)

/** The e-mail field with its name, the tick once it reads as an address, and what is wrong with it. */
@Composable
private fun EmailField(state: AuthUiState, viewModel: AuthViewModel, error: String?, required: Boolean = false) {
    val wrong = state.emailInvalid || (required && state.email.isEmpty())
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.rise().padding(top = 4.dp)) {
        FieldLabel(str(R.string.p_email))
        LhField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            placeholder = "you@example.com",
            keyboardType = KeyboardType.Email,
            isError = wrong || error != null,
            trailing = { FieldTick(state.email.isNotEmpty() && !state.emailInvalid) },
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
        0 -> {
            SheetTitle(str(R.string.px_what_is_your_email))
            Mut(str(R.string.p_one_account_per_parent_your))
            EmailField(state, viewModel, error = null)
            AuthButton(
                text = str(com.shahaabapps.core.ui.R.string.ui_next),
                enabled = state.email.isNotEmpty() && !state.emailInvalid,
                loading = false,
                onClick = { onStep(1) },
                tall = false,
            )
            AuthLinkLine(str(R.string.p_already_have_an_account), str(R.string.p_sign_in)) { viewModel.setMode(AuthMode.SIGN_IN) }
        }
        1 -> {
            SheetTitle(str(R.string.px_make_a_password))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(str(R.string.p_password))
                LhPasswordField(value = state.password, onValueChange = viewModel::onPasswordChange)
            }
            PasswordRules(state.password)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(str(R.string.px_password_again))
                LhPasswordField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    isError = state.passwordsMismatch,
                    matches = state.confirmPassword.isNotEmpty() && state.confirmPassword == state.password,
                )
                if (state.passwordsMismatch) FieldError(str(R.string.p_passwords_dont_match))
            }
            AuthButton(
                text = str(com.shahaabapps.core.ui.R.string.ui_next),
                enabled = PasswordRule.problem(state.password) == null && state.confirmPassword == state.password,
                loading = false,
                onClick = { onStep(SIGN_UP_STEPS - 1) },
                tall = false,
            )
        }
        else -> {
            val says = str(R.string.p_im_the_parent_or_guardian_and)
            SheetTitle(str(R.string.px_sign_here))
            // "Terms" and "Privacy Policy" are plain words: the app has no page or address for them yet.
            Mut(says)
            SignBox(signed = agreed, says = says, onChange = onAgreed)
            state.errorMessage?.let { FieldError(it) }
            AuthButton(
                text = str(R.string.p_create_account),
                enabled = state.canSubmit && agreed,
                loading = state.isSubmitting,
                onClick = viewModel::submit,
            )
        }
    }
}

/** "Check your inbox", after a reset link was asked for. */
@Composable
private fun ColumnScope.ForgotSent(email: String, sending: Boolean, onAgain: () -> Unit) {
    val context = LocalContext.current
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
        onClick = onAgain,
        tall = false,
        soft = true,
    )
}

/** The envelope's flight: how long, when it first touches down, and how the flap then closes. */
/** The envelope is 84 tall for every 120 wide. */
private const val ENVELOPE_SHAPE = 0.7f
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
