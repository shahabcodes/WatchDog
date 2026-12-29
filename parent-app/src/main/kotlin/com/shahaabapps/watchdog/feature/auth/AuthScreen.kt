package com.shahaabapps.watchdog.feature.auth

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.watchdog.R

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
        if (showWelcome) {
            WelcomeScreen(
                onCreateAccount = { viewModel.setMode(AuthMode.SIGN_UP); showWelcome = false },
                onSignIn = { viewModel.setMode(AuthMode.SIGN_IN); showWelcome = false },
            )
        } else {
            AuthScreen(onBack = { showWelcome = true }, systemBack = true, viewModel = viewModel)
        }
    }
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
    LaunchedEffect(state.mode) { if (!state.isSignUp) step = 0 }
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

    when {
        // Two-step sign-in: shown after a correct password when the account has an authenticator app.
        state.mfaRequired && !state.useBackupCode -> MfaCodeScreen(state, viewModel, onBack = back, modifier = modifier)
        state.mfaRequired -> AuthStage(SKY, back, modifier, sky = { StageMark() }) { BackupCodeStep(state, viewModel) }
        forgotSent -> AuthStage(SKY_FORGOT, back, modifier, centered = true, sky = { Envelope() }) {
            ForgotSent(email = state.email, sending = state.isSubmitting, onAgain = viewModel::submit)
        }
        state.isSignUp -> AuthStage(
            SKY_SIGN_UP,
            back,
            modifier,
            sky = { StepWire(step, Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp)) },
        ) {
            SignUpStep(state, viewModel, step, agreed, onAgreed = { agreed = it }, onStep = { step = it })
        }
        else -> AuthStage(
            SKY,
            back,
            modifier,
            // With the keyboard up the sky is a strip: the mark stays on it, small, so its closed eyes are still seen.
            typingSky = { TypingMark(eyesClosed = hiding, sheetOverlap = SHEET_OVERLAP) },
            sky = { StageMark(eyesClosed = hiding) },
        ) {
            SignInForm(state, viewModel, onHiding = { hiding = it })
        }
    }
}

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
                .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 26.dp),
            content = sheet,
        )
    }
}

/** The mark on the sky, a little left of the middle, clear of the sheet's top edge. */
@Composable
private fun BoxScope.StageMark(eyesClosed: Boolean = false) {
    BrandMark(
        size = 126.dp,
        modifier = Modifier.align(Alignment.BottomCenter).offset(x = (-5).dp).padding(bottom = 36.dp),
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
    SheetTitle(str(R.string.p_welcome_back))
    Mut(str(R.string.p_sign_in_to_check_in_on_your_family))
    EmailField(state, viewModel, error = if (forgot) state.errorMessage else null, required = needEmail)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        modifier = Modifier.align(Alignment.End).offset(y = (-6).dp),
    )
    AuthButton(
        text = str(R.string.p_sign_in),
        // What sign-in itself needs, also after a reset link could not be sent.
        enabled = state.copy(mode = AuthMode.SIGN_IN).canSubmit,
        loading = state.isSubmitting && !forgot,
        onClick = {
            if (forgot) viewModel.setMode(AuthMode.SIGN_IN)
            viewModel.submit()
        },
    )
    AuthLinkLine(str(R.string.px_auth_new_here), str(R.string.p_create_an_account)) { viewModel.setMode(AuthMode.SIGN_UP) }
}

/** The e-mail field with its name, the tick once it reads as an address, and what is wrong with it. */
@Composable
private fun EmailField(state: AuthUiState, viewModel: AuthViewModel, error: String?, required: Boolean = false) {
    val wrong = state.emailInvalid || (required && state.email.isEmpty())
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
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

/** The envelope on the sky: white, with a lilac flap and a small amber seal. */
@Composable
private fun BoxScope.Envelope() {
    Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 52.dp).size(width = 172.dp, height = 120.4.dp)) {
        // Drawn in the prototype's box: 120 wide, 84 tall.
        val k = size.width / 120f
        fun shape(vararg points: Float) = Path().apply {
            moveTo(points[0] * k, points[1] * k)
            for (i in 2 until points.size step 2) lineTo(points[i] * k, points[i + 1] * k)
            close()
        }
        drawRect(Color.White, topLeft = Offset(4f * k, 6f * k), size = Size(112f * k, 72f * k))
        drawPath(shape(4f, 78f, 48f, 40f, 72f, 40f, 116f, 78f), Color(0xFFE4E0FA))
        drawPath(shape(4f, 6f, 60f, 50f, 116f, 6f), Color(0xFFCFC9EC))
        drawPath(shape(60f, 38f, 69f, 47f, 60f, 56f, 51f, 47f), AUTH_AMBER)
    }
}
