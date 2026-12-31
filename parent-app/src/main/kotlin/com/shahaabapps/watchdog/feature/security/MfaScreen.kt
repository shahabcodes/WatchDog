package com.shahaabapps.watchdog.feature.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.TotpEnrollment
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.PopEasing
import com.shahaabapps.core.ui.components.RisingLetters
import com.shahaabapps.core.ui.components.lingering
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.AuthButton
import com.shahaabapps.watchdog.feature.auth.AuthNote
import com.shahaabapps.watchdog.feature.auth.CodeTicket
import com.shahaabapps.watchdog.feature.auth.DOT
import com.shahaabapps.watchdog.feature.auth.FieldError
import com.shahaabapps.watchdog.feature.auth.FieldLabel
import com.shahaabapps.watchdog.feature.auth.INK_ON_PALE
import com.shahaabapps.watchdog.feature.auth.LhPasswordField
import com.shahaabapps.watchdog.feature.auth.LocalSkyMemory
import com.shahaabapps.watchdog.feature.auth.MarkMood
import com.shahaabapps.watchdog.feature.auth.PASSWORD_TICK_MS
import com.shahaabapps.watchdog.feature.auth.SkyMemory
import com.shahaabapps.watchdog.feature.auth.StageMark
import com.shahaabapps.watchdog.util.SecureScreen
import com.shahaabapps.watchdog.util.copySensitive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How tall the sky is on each page, from the top of the screen. */
private val SKY_OVERVIEW = 330.dp
private const val SKY_OVERVIEW_SHARE = 0.42f
private val SKY_EMAIL = 320.dp
private val SKY_PASSWORD = 246.dp
private val SKY_WIRE = 252.dp

/** The pages of two-step sign-in, as they are seen: a step of the view model can be two of them. */
private enum class MfaPage { OVERVIEW, VERIFY_EMAIL, PASSWORD, CODE, BACKUP_CODE, CONNECT, TYPE_CODE, CODES }

private fun pageOf(state: MfaUiState, typingCode: Boolean): MfaPage = when (state.step) {
    MfaStep.OVERVIEW -> MfaPage.OVERVIEW
    MfaStep.VERIFY_EMAIL -> MfaPage.VERIFY_EMAIL
    MfaStep.REAUTH -> MfaPage.PASSWORD
    MfaStep.REAUTH_CODE -> if (state.useBackupCode) MfaPage.BACKUP_CODE else MfaPage.CODE
    MfaStep.ENROLL -> if (typingCode) MfaPage.TYPE_CODE else MfaPage.CONNECT
    MfaStep.CODES -> MfaPage.CODES
}

/** Whether a page was left because what it sent was taken: its button then shows the tick before the next page. */
private fun wasTaken(from: MfaPage, to: MfaPage, state: MfaUiState): Boolean {
    // "Back" also leads to the overview, but has nothing to say there.
    val on = state.error == null && (to != MfaPage.OVERVIEW || state.info != null)
    return when (from) {
        MfaPage.PASSWORD -> on
        MfaPage.BACKUP_CODE -> on && to == MfaPage.OVERVIEW
        else -> false
    }
}

@Composable
fun MfaScreen(
    onBack: () -> Unit,
    viewModel: MfaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // QR codes, setup keys and backup codes: keep them out of screenshots/Recents.
    SecureScreen()

    // Connecting the authenticator is two pages over one step: the code to scan, then the six numbers.
    var typingCode by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.step) { if (state.step != MfaStep.ENROLL) typingCode = false }

    // Back goes one page back inside a step. From the first page, and from the backup codes
    // (shown once), it leaves, as before.
    val leaves = state.step == MfaStep.OVERVIEW || state.step == MfaStep.CODES
    val oneBack: () -> Unit = when {
        leaves -> onBack
        state.step == MfaStep.ENROLL && typingCode -> { { typingCode = false } }
        state.step == MfaStep.REAUTH_CODE && state.useBackupCode -> viewModel::toggleBackupCode
        else -> viewModel::cancel
    }
    val now = pageOf(state, typingCode)
    // A password or a backup code that was taken shows its tick, and the mark flies off, before the next page.
    val page = lingering(now, PASSWORD_TICK_MS) { from, to -> wasTaken(from, to, state) }
    val leaving = page != now
    // Nothing to go back to while the tick shows: what it leads to may be shown only once.
    val back: () -> Unit = { if (!leaving) oneBack() }
    BackHandler(enabled = !leaves || leaving, onBack = back)

    // A right code keeps its page a moment longer, while its tiles spiral into the mark.
    val codePage = remember { CodePageMemory() }
    val onCodePage = (state.step == MfaStep.ENROLL && typingCode) || (state.step == MfaStep.REAUTH_CODE && !state.useBackupCode)
    val codeTaken = state.error == null && (state.step == MfaStep.CODES || (state.step == MfaStep.OVERVIEW && state.info != null))
    // What the code did, said over the tiles as they go in. The page remembers what it was asked for.
    var asked by remember { mutableStateOf(state.intent) }
    state.intent?.let { asked = it }
    val did = when {
        state.step == MfaStep.OVERVIEW -> R.string.qi_two_steps_are_off to R.string.qi_only_your_password_from_now_on
        asked == MfaIntent.REGENERATE -> R.string.qi_here_are_new_codes to R.string.qi_the_old_ones_stopped_working
        else -> R.string.qi_two_steps_are_on to R.string.qi_keep_the_backup_codes_on_the_next_page
    }
    val farewell = codeFarewell(
        codePage,
        showing = onCodePage,
        accepted = codeTaken,
        doneTitle = str(did.first),
        doneLine = str(did.second),
    )
    // Each page's sky goes on from where the one before left it.
    val sky = remember { SkyMemory() }
    if (farewell != null) {
        CompositionLocalProvider(LocalSkyMemory provides sky) { CodeFarewellPage(farewell, codePage) }
        return
    }

    // The backup codes that were just saved fly up from their page into the ring on the next one.
    val toRing = remember { CodesToRing() }
    CompositionLocalProvider(LocalSkyMemory provides sky) {
        when (page) {
            MfaPage.OVERVIEW -> OverviewPage(state, viewModel, back, toRing)
            MfaPage.VERIFY_EMAIL -> VerifyEmailPage(state, viewModel, back)
            MfaPage.PASSWORD -> PasswordPage(state, viewModel, back, taken = leaving)
            MfaPage.BACKUP_CODE -> BackupCodePage(state, viewModel, back, taken = leaving)
            MfaPage.CODE -> ReauthCodePage(state, viewModel, back, codePage)
            MfaPage.TYPE_CODE -> TypeCodePage(state, viewModel, back, codePage)
            MfaPage.CONNECT -> ConnectPage(state, back, onAdded = { typingCode = true })
            MfaPage.CODES -> CodesPage(state, viewModel, back, toRing)
        }
    }
}

/** Step 2 of 3: the six numbers the authenticator shows. */
@Composable
private fun TypeCodePage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit, memory: CodePageMemory) {
    MfaCodePage(
        state = CodePageState(
            title = str(R.string.py_type_the_code_it_shows),
            line = str(R.string.py_step_2_of_3_its_in_your),
            error = state.error,
            code = state.code,
            busy = state.busy,
        ),
        onBack = onBack,
        onCode = viewModel::onCode,
        onComplete = viewModel::confirmEnroll,
        memory = memory,
    )
}

/** Off: "Add a second key". On: how many backup codes are left, new ones, and turning it off. */
@Composable
private fun OverviewPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit, toRing: CodesToRing) {
    // What has just been done is said once, in the app's note bar.
    LaunchedEffect(state.info) {
        state.info?.let {
            OkToasts.show(it)
            viewModel.clearInfo()
        }
    }
    // The second key: dragged up to its place, or sent there by the button. Both ask for the same thing.
    val key = remember { SecondKey() }
    val still = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    // On a short phone the sky keeps to its share of the screen.
    val sky = minOf(SKY_OVERVIEW, LocalConfiguration.current.screenHeightDp.dp * SKY_OVERVIEW_SHARE)
    MfaStage(
        skyHeight = sky,
        onBack = onBack,
        over = { if (state.enrolled) CodesToRingLayer(toRing, sky) else SecondKeyLayer(key) },
        sky = {
            if (state.enrolled) {
                CodesRingArt(state.codeStatus?.remaining, toRing.spin, landing = toRing.flying.isNotEmpty())
            } else {
                TwoKeysArt(key)
            }
        },
    ) {
        StepTitle(str(if (state.enrolled) R.string.px_two_step_sign_in_is_on else R.string.px_add_a_second_key))
        Lead(str(if (state.enrolled) R.string.px_after_your_password_okiddo_asks else R.string.px_your_password_is_the_first))
        state.error?.let { ErrorText(it) }
        if (state.enrolled) {
            BackupCodesCard(state.codeStatus)
            OkSoftButton(str(R.string.p_get_new_backup_codes), viewModel::startRegenerate)
            QuietButton(str(R.string.px_turn_it_off), viewModel::startDisable, danger = true)
        } else {
            SecondKeyRow(key, onPlaced = viewModel::startEnable)
            CupertinoPrimaryButton(
                text = str(R.string.px_turn_it_on),
                onClick = { scope.launch { key.place(still, density, then = viewModel::startEnable) } },
                enabled = !key.sent,
            )
        }
    }
}

@Composable
private fun VerifyEmailPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit) {
    // Sending the link once more says "Sent again" and flies the envelope in again.
    var again by remember { mutableStateOf(false) }
    LaunchedEffect(state.busy) {
        if (state.busy || !again) return@LaunchedEffect
        again = false
        if (state.error == null) OkToasts.show(str(R.string.qi_sent_again))
    }
    MfaStage(skyHeight = SKY_EMAIL, onBack = onBack, centered = true, sky = { EnvelopeArt(again) }) {
        StepTitle(str(R.string.p_verify_your_email_first), centered = true)
        Lead(
            str(R.string.py_two_step_needs_an_email_that_is, state.email.ifBlank { str(R.string.pa_your_email) }),
            centered = true,
        )
        state.info?.let { InfoText(it) }
        state.error?.let { ErrorText(it) }
        if (state.verificationSent) {
            // Once the link is sent, "I've verified" is the main thing to press and sending again the quiet one.
            CupertinoPrimaryButton(text = str(R.string.px_ive_verified_it), onClick = viewModel::checkedVerification, enabled = !state.busy)
            OkSoftButton(
                str(R.string.px_send_the_link_again),
                {
                    again = true
                    viewModel.sendVerificationEmail()
                },
                enabled = !state.busy,
            )
        } else {
            CupertinoPrimaryButton(
                text = str(R.string.p_send_verification_email),
                onClick = viewModel::sendVerificationEmail,
                enabled = !state.busy,
            )
        }
    }
}

/**
 * The password again, before anything about two-step sign-in changes. Once it was [taken] the button
 * shows its tick and the mark flies off. "Continue" can always be pressed: with nothing typed the field
 * says so and nothing is sent.
 */
@Composable
private fun PasswordPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit, taken: Boolean) {
    var missing by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    // The app forgets the password the moment it is taken: the field keeps as many dots while the tick shows.
    var dots by remember { mutableIntStateOf(0) }
    if (!taken) dots = state.password.length
    // The mark does not look while a hidden password is typed, peeks at a shown one, and shakes its head at a wrong one.
    val mood = remember { MarkMood() }
    var hiding by remember { mutableStateOf(false) }
    var peeking by remember { mutableStateOf(false) }
    LaunchedEffect(hiding, peeking) {
        when {
            hiding -> mood.password(hidden = true)
            peeking -> mood.password(hidden = false)
            else -> mood.rest()
        }
    }
    LaunchedEffect(state.error) { if (state.error != null) mood.shake() }
    MfaStage(
        skyHeight = SKY_PASSWORD,
        onBack = onBack,
        typingSky = { TypingMarkArt(eyesClosed = false, mood = mood) },
        sky = { StageMark(mood, lifting = taken) },
    ) {
        StepTitle(str(R.string.p_confirm_your_password))
        Lead(
            str(
                when (state.intent) {
                    MfaIntent.DISABLE -> R.string.py_for_your_security_before_two_step_off
                    MfaIntent.REGENERATE -> R.string.py_for_your_security_before_new_codes
                    MfaIntent.ENABLE, null -> R.string.py_for_your_security_before_two_step_on
                },
            ),
        )
        val goOn: () -> Unit = {
            asked++
            if (state.password.isEmpty()) {
                missing = true
                mood.shake()
            } else {
                viewModel.submitReauth()
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.rise()) {
            FieldLabel(str(R.string.p_password))
            LhPasswordField(
                value = if (taken) DOT.repeat(dots) else state.password,
                onValueChange = {
                    if (!taken) {
                        missing = false
                        viewModel.onPassword(it)
                    }
                },
                isError = state.error != null || missing,
                again = asked,
                onHiding = { hiding = it },
                onPeeking = { peeking = it },
                onDone = { if (!state.busy && !taken) goOn() },
            )
            state.error?.let { FieldError(it) }
            if (missing) FieldError(str(R.string.p_your_password_is_incorrect))
        }
        // The button turns into a circle with a spinner while the password is checked, as on Sign in.
        AuthButton(
            text = str(R.string.p_t_continue),
            enabled = true,
            loading = state.busy || taken,
            onClick = goOn,
            done = taken,
        )
    }
}

/** The six numbers, when the account already has two steps: before new codes, or before turning it off. */
@Composable
private fun ReauthCodePage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit, memory: CodePageMemory) {
    MfaCodePage(
        state = CodePageState(
            title = str(R.string.px_enter_your_6_digit_code),
            line = str(
                when (state.intent) {
                    MfaIntent.DISABLE -> R.string.py_then_two_step_sign_in_turns_off
                    MfaIntent.REGENERATE -> R.string.py_then_you_get_ten_new_backup_codes
                    MfaIntent.ENABLE, null -> R.string.px_its_in_your_authenticator_app
                },
            ),
            error = state.error,
            code = state.code,
            busy = state.busy,
        ),
        onBack = onBack,
        onCode = viewModel::onCode,
        onComplete = viewModel::submitReauthCode,
        // A backup code here turns two-step sign-in off, so it is offered on the way to turning it off.
        below = if (state.intent == MfaIntent.DISABLE) {
            { QuietButton(str(R.string.px_use_a_backup_code), viewModel::toggleBackupCode) }
        } else {
            null
        },
        memory = memory,
    )
}

/** Lost the authenticator: one of the ten codes turns two-step sign-in off. Once it was [taken] the button shows its tick. */
@Composable
private fun BackupCodePage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit, taken: Boolean) {
    var missing by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    // The app forgets the code the moment it is taken: the ticket keeps it while the tick shows.
    var written by remember { mutableStateOf("") }
    if (!taken) written = state.backupCode
    val mood = remember { MarkMood() }
    val typed = written.length
    LaunchedEffect(typed) { if (typed > 0) mood.follow(typed * 2) else mood.rest() }
    LaunchedEffect(state.error) { if (state.error != null) mood.shake() }
    MfaStage(
        skyHeight = SKY_PASSWORD,
        onBack = onBack,
        typingSky = { TypingMarkArt(eyesClosed = false, mood = mood) },
        sky = { StageMark(mood, lifting = taken) },
    ) {
        StepTitle(str(R.string.px_type_one_of_your_ten_codes))
        Lead(str(R.string.px_each_code_works_once))
        // The same ticket of ten places as on the sign-in page.
        CodeTicket(
            value = written,
            onValueChange = {
                if (!taken) {
                    missing = false
                    viewModel.onBackupCode(it)
                }
            },
            isError = state.error != null || missing,
            label = str(R.string.p_backup_code),
            again = asked,
        )
        state.error?.let { FieldError(it) }
        if (missing) FieldError(str(R.string.ql_a_backup_code_has_10_letters_and_numbers))
        AuthNote(OkIcons.Key, NOTE_AMBER, str(R.string.px_this_turns_two_step_sign_in_off))
        AuthButton(
            text = str(R.string.px_turn_it_off),
            enabled = true,
            loading = state.busy || taken,
            onClick = {
                asked++
                if (state.backupCode.isBlank()) {
                    missing = true
                    mood.shake()
                } else {
                    viewModel.submitReauthCode()
                }
            },
            done = taken,
        )
    }
}

/** Step 1 of 3: the code to scan, or the key to type, and a way to open an authenticator on this phone. */
@Composable
private fun ConnectPage(state: MfaUiState, onBack: () -> Unit, onAdded: () -> Unit) {
    val context = LocalContext.current
    var showKey by rememberSaveable { mutableStateOf(false) }
    // The key was copied: its groups turn green one after another and the button says so for a moment.
    var copies by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    // The code puts itself together once; turned back from the key, or the phone turned round, it is simply there.
    var built by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        copied = true
        delay(COPIED_MS)
        copied = false
    }
    MfaStage(skyHeight = SKY_WIRE, onBack = onBack, sky = { MfaWire(0) }) {
        StepTitle(str(if (showKey) R.string.py_or_type_in_this_key else R.string.p_scan_this_code))
        Lead(str(if (showKey) R.string.py_in_your_authenticator_app_choose else R.string.py_use_google_authenticator_or_a))
        state.error?.let { ErrorText(it) }
        val enrollment = state.enrollment
        if (enrollment != null) {
            ConnectCard(
                enrollment,
                showKey,
                copied,
                built,
                onBuilt = { built = true },
                onFlip = {
                    built = true
                    showKey = !showKey
                },
            )
            Lead(str(R.string.py_is_that_app_on_this_phone), centered = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OkSoftButton(str(R.string.py_open_the_app), { openAuthenticator(context, enrollment.otpauthUrl) }, Modifier.weight(1f))
                OkSoftButton(
                    str(if (copied) R.string.py_key_copied else R.string.py_copy_the_key),
                    {
                        built = true
                        showKey = true
                        copySensitive(context, str(R.string.p_t_2fa_key), enrollment.sharedKey)
                        copies++
                    },
                    Modifier.weight(1f),
                )
            }
            CupertinoPrimaryButton(text = str(R.string.py_i_added_it), onClick = onAdded)
        }
    }
}

/** How long "Copied" stays, and how far apart the boxes turn green. */
private const val COPIED_MS = 2400L
private const val COPIED_STEP_MS = 60L
private const val TICK_STEP_MS = 45
private const val TICK_POP_MS = 350
private val TICK_POP = CubicBezierEasing(0.3f, 2f, 0.45f, 1f)
private val COPIED_GREEN = Color(0xFF137A56)
private val NOTE_AMBER = Color(0xFFC77700)

private const val FLIP_MS = 650
private const val HALF_TURN = 180f
private const val FLIP_DEPTH = 12f
private val FLIP_EASING = CubicBezierEasing(0.35f, 1.35f, 0.45f, 1f)

/** The shine that runs down the QR code: a band with a bright lower edge. One sweep, then a rest, over and over. */
private const val SHINE_MS = 3200
private const val SHINE_WAIT_MS = 1500
private const val SHINE_SWEEP = 0.55f
private val SHINE = Color(0xFF2F86FA)
private const val SHINE_ALPHA = 0.24f
private val SHINE_TALL = 54.dp
private val SHINE_EDGE = 2.5.dp
private val SHINE_FROM = 58.dp
private val SHINE_EASING = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/**
 * The QR code on its white card; a tap turns the card over to the setup key, and back. The card is white
 * in the dark theme too: the code needs a white border to be read.
 */
@Composable
private fun ColumnScope.ConnectCard(
    enrollment: TotpEnrollment,
    showKey: Boolean,
    copied: Boolean,
    built: Boolean,
    onBuilt: () -> Unit,
    onFlip: () -> Unit,
) {
    val said = str(if (showKey) R.string.py_setup_key_tap_to_see_the_qr_code else R.string.py_qr_code_tap_to_see_the_key)
    val still = rememberReducedMotion()
    val flip = tween<Float>(if (still) 0 else FLIP_MS, easing = FLIP_EASING)
    val turned by animateFloatAsState(if (showKey) 1f else 0f, flip, label = "connectCard")
    val back = turned > HALF
    val side = (LocalConfiguration.current.screenHeightDp.dp * CARD_SHARE).coerceIn(CARD_LEAST, CARD_MOST)
    val shine = if (still || back) null else rememberQrShine()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .rise()
            .align(Alignment.CenterHorizontally)
            .size(side)
            .graphicsLayer {
                // Past half-way the other face is drawn, turned the rest of the way so it reads the right way round.
                rotationY = (if (back) turned - 1f else turned) * HALF_TURN
                cameraDistance = FLIP_DEPTH * density
            }
            .clip(CARD)
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onFlip)
            .semantics { contentDescription = said }
            .drawWithContent {
                drawContent()
                shine?.let { qrShine(it.value) }
            }
            .padding(if (back) KEY_MARGIN else QR_MARGIN),
    ) {
        if (back) {
            KeyFace(enrollment.sharedKey, copied, side)
        } else {
            QrImage(content = enrollment.otpauthUrl, modifier = Modifier.fillMaxSize(), built = built, onBuilt = onBuilt)
        }
    }
}

/** The card is 27% of the screen, within these; the code keeps a white border of more than four of its squares. */
private const val CARD_SHARE = 0.27f
private val CARD_LEAST = 152.dp
private val CARD_MOST = 204.dp
private val QR_MARGIN = 18.dp
private val KEY_MARGIN = 10.dp

/** The back of the card: the setup key in groups of four, and what a tap does. */
@Composable
private fun KeyFace(key: String, copied: Boolean, side: Dp) {
    val rows = key.chunked(KEY_GROUP).chunked(2)
    // A long key has more rows, and a short phone a smaller card: the boxes are as tall as there is room for.
    val room = side - KEY_MARGIN * 2 - KEY_WORDS - KEY_GAP * (rows.size - 1)
    val tall = (room / rows.size.coerceAtLeast(1)).coerceIn(20.dp, 36.dp)
    Text(str(R.string.py_setup_key), style = SMALL, color = KEY_SECOND)
    // The key reads from left to right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            rows.forEachIndexed { row, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    pair.forEachIndexed { col, group -> KeyGroup(group, copied, place = row * 2 + col, tall = tall) }
                }
            }
        }
    }
    Text(str(if (copied) R.string.qi_copied else R.string.py_show_qr_code), style = SMALL, color = KEY_LINK)
}

private val KEY_GAP = 6.dp

/** The two lines of words over and under the key, with a little air. */
private val KEY_WORDS = 46.dp
private val KEY_SECOND = Color(0xFF5B6780)
private val KEY_LINK = Color(0xFF1B5BE0)
private val KEY_BOX = Color(0xFFECF1FA)

/** How far down the card the shine is, 0 to 1; past 1 it rests. */
@Composable
private fun rememberQrShine(): State<Float> = rememberInfiniteTransition(label = "qrShine").animateFloat(
    0f,
    1f / SHINE_SWEEP,
    infiniteRepeatable(tween(SHINE_MS, easing = LinearEasing), RepeatMode.Restart, StartOffset(SHINE_WAIT_MS)),
    label = "qrShineSweep",
)

/** The shine [along] its way down: from above the card to below it. So pale that the code under it still reads. */
private fun DrawScope.qrShine(along: Float) {
    if (along >= 1f) return
    val tall = SHINE_TALL.toPx()
    val from = -SHINE_FROM.toPx()
    val top = from + (size.height + SHINE_EDGE.toPx() - from) * SHINE_EASING.transform(along)
    val band = Brush.verticalGradient(listOf(SHINE.copy(alpha = 0f), SHINE.copy(alpha = SHINE_ALPHA)), startY = top, endY = top + tall)
    drawRect(band, Offset(0f, top), Size(size.width, tall))
    drawRect(SHINE, Offset(0f, top + tall - SHINE_EDGE.toPx()), Size(size.width, SHINE_EDGE.toPx()))
}

private const val HALF = 0.5f

/** Four letters of the setup key in their own box. Once [copied] it jumps and turns green, each box a little after the one before. */
@Composable
private fun KeyGroup(text: String, copied: Boolean, place: Int, tall: Dp) {
    val still = rememberReducedMotion()
    val green = remember { Animatable(0f) }
    val jump = remember { Animatable(0f) }
    LaunchedEffect(copied, still) {
        if (!copied || still) {
            green.snapTo(if (copied) 1f else 0f)
            jump.snapTo(0f)
            return@LaunchedEffect
        }
        delay(place * COPIED_STEP_MS)
        launch { green.animateTo(1f, tween(COPIED_UP_MS)) }
        jump.animateTo(1f, tween(COPIED_UP_MS, easing = PopEasing))
        jump.animateTo(0f, tween(COPIED_DOWN_MS, easing = PopEasing))
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(76.dp)
            .height(tall)
            .graphicsLayer {
                translationY = -COPIED_JUMP.toPx() * jump.value
                scaleX = 1f + COPIED_GROWS * jump.value
                scaleY = 1f + COPIED_GROWS * jump.value
            }
            .clip(RoundedCornerShape(11.dp))
            .drawBehind { drawRect(lerp(KEY_BOX, COPIED_GREEN, green.value)) },
    ) {
        Text(text, style = KEY_TEXT, color = if (green.value > HALF) Color.White else INK_ON_PALE, maxLines = 1)
    }
}

private const val COPIED_UP_MS = 200
private const val COPIED_DOWN_MS = 300
private const val COPIED_GROWS = 0.08f
private val COPIED_JUMP = 7.dp

/** Hands the setup link to an authenticator app on this phone, if there is one that takes it. */
private fun openAuthenticator(context: Context, otpauthUrl: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(otpauthUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        OkToasts.show(str(R.string.py_no_authenticator_app_on_this_phone))
    }
}

/** Step 3 of 3: the ten backup codes, shown once. */
@Composable
private fun CodesPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit, toRing: CodesToRing) {
    val context = LocalContext.current
    val still = rememberReducedMotion()
    val allCodes = state.backupCodes.joinToString("\n")
    // Copied: a tick pops on each box, one after another, and stays; the button says so for a moment.
    var copies by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        copied = true
        delay(COPIED_MS)
        copied = false
    }
    MfaStage(skyHeight = SKY_WIRE, onBack = onBack, sky = { MfaWire(2) }) {
        StepTitle(str(R.string.p_save_your_backup_codes))
        Lead(str(R.string.px_each_one_signs_you_in_once))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            state.backupCodes.chunked(2).forEachIndexed { row, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEachIndexed { col, c ->
                        val place = row * 2 + col
                        val chip = Modifier.weight(1f).onGloballyPositioned { toRing.standsAt(place, c, it) }.fallIn(place)
                        BackupCodeChip(c, chip, copied = copies > 0, place = place)
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OkSoftButton(
                str(if (copied) R.string.qi_copied else R.string.p_copy_all),
                {
                    copySensitive(context, str(R.string.p_backup_codes), allCodes)
                    copies++
                    OkToasts.show(str(R.string.p_backup_codes_copied))
                },
                Modifier.weight(1f),
            )
            OkSoftButton(
                str(R.string.p_share_save),
                {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, str(R.string.pa_okiddo_backup_codes))
                        putExtra(Intent.EXTRA_TEXT, str(R.string.pa_okiddo_two_factor_backup_codes) + "\n\n$allCodes")
                    }
                    context.startActivity(Intent.createChooser(send, str(R.string.p_save_backup_codes)))
                },
                Modifier.weight(1f),
            )
        }
        CupertinoPrimaryButton(
            text = str(R.string.p_ive_saved_them),
            onClick = {
                toRing.leave(still)
                viewModel.doneWithCodes()
            },
        )
    }
}

/** The name of a step, as the page's heading. */
@Composable
private fun StepTitle(text: String, centered: Boolean = false) {
    RisingLetters(
        text,
        style = OkType.sheetTitle.copy(fontSize = 29.sp, lineHeight = 32.sp),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = if (centered) TextAlign.Center else null,
        modifier = Modifier.rise().semantics { heading() },
    )
}

/** The line under a title, in second text. */
@Composable
private fun Lead(text: String, centered: Boolean = false) {
    Text(
        text,
        style = OkType.body.copy(fontSize = 16.sp, lineHeight = 22.sp),
        color = AppTheme.colors.secondaryLabel,
        textAlign = if (centered) TextAlign.Center else null,
        modifier = if (centered) Modifier.rise().fillMaxWidth() else Modifier.rise(),
    )
}

private const val FALL_MS = 550
private const val FALL_WAIT_MS = 200
private const val FALL_STEP_MS = 55
private val FALL_FROM = 210.dp
private val FALL_FAN = 14.dp
private const val FALL_TURN = 9f
private const val FALL_SMALL = 0.4f
private const val FALL_MIDDLE = 4.5f
private val FALL_EASING = CubicBezierEasing(0.2f, 1.25f, 0.4f, 1f)

/** A backup code dropping into its place from above, fanned out like a dealt hand; [place] is its number, 0 to 9. */
@Composable
private fun Modifier.fallIn(place: Int): Modifier {
    if (rememberReducedMotion()) return this
    val landed = remember { Animatable(0f) }
    LaunchedEffect(Unit) { landed.animateTo(1f, tween(FALL_MS, FALL_WAIT_MS + place * FALL_STEP_MS, FALL_EASING)) }
    return graphicsLayer {
        val left = 1f - landed.value
        val off = place - FALL_MIDDLE
        translationX = -off * FALL_FAN.toPx() * left
        translationY = -FALL_FROM.toPx() * left
        rotationZ = off * FALL_TURN * left
        val size = 1f - (1f - FALL_SMALL) * left
        scaleX = size
        scaleY = size
        alpha = (landed.value * 2f).coerceIn(0f, 1f)
    }
}

/** One backup code in its own box, torn at both ends like a ticket. Once [copied] a green tick pops on its corner. */
@Composable
private fun BackupCodeChip(code: String, modifier: Modifier = Modifier, copied: Boolean = false, place: Int = 0) {
    val shape = RoundedCornerShape(12.dp)
    val still = rememberReducedMotion()
    val tick by animateFloatAsState(
        if (copied) 1f else 0f,
        if (still || !copied) tween(0) else tween(TICK_POP_MS, place * TICK_STEP_MS, TICK_POP),
        label = "codeCopied",
    )
    val page = AppTheme.colors.groupedBackground
    val line = AppTheme.colors.strongLine
    Box(contentAlignment = Alignment.Center, modifier = modifier.height(42.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(AppTheme.colors.card)
                .border(1.5.dp, line, shape)
                .drawWithContent {
                    drawContent()
                    tear(0f, page, line)
                    tear(size.width, page, line)
                },
        ) {
            Text(
                code,
                style = OkType.label.copy(fontSize = 15.5.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
        }
        if (tick > 0f) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-5).dp)
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = tick
                        scaleY = tick
                    }
                    .clip(CircleShape)
                    .background(COPIED_GREEN),
            ) {
                Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}

/** The small bite out of a ticket's side at [x]. */
private fun DrawScope.tear(x: Float, page: Color, line: Color) {
    val middle = Offset(x, size.height / 2f)
    drawCircle(page, TEAR.toPx(), middle)
    drawCircle(line, TEAR.toPx(), middle, style = Stroke(TEAR_LINE.toPx()))
}

private val TEAR = 4.5.dp
private val TEAR_LINE = 1.5.dp

private val CARD = RoundedCornerShape(28.dp)
private val SMALL = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp)
private val KEY_TEXT = OkType.label.copy(fontSize = 17.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)

/** The setup key is read in groups of four. */
private const val KEY_GROUP = 4
