package com.shahaabapps.watchdog.feature.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.TotpEnrollment
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.RisingLetters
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
import com.shahaabapps.watchdog.feature.auth.FieldLabel
import com.shahaabapps.watchdog.feature.auth.LhPasswordField
import com.shahaabapps.watchdog.feature.auth.MarkMood
import com.shahaabapps.watchdog.util.SecureScreen
import com.shahaabapps.watchdog.util.copySensitive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How tall the sky is on each page, from the top of the screen. */
private val SKY_OVERVIEW = 286.dp
private val SKY_EMAIL = 276.dp
private val SKY_PASSWORD = 206.dp
private val SKY_WIRE = 214.dp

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
    val back: () -> Unit = when {
        leaves -> onBack
        state.step == MfaStep.ENROLL && typingCode -> { { typingCode = false } }
        state.step == MfaStep.REAUTH_CODE && state.useBackupCode -> viewModel::toggleBackupCode
        else -> viewModel::cancel
    }
    BackHandler(enabled = !leaves, onBack = back)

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
    if (farewell != null) {
        CodeFarewellPage(farewell, codePage)
        return
    }

    when (state.step) {
        MfaStep.OVERVIEW -> OverviewPage(state, viewModel, back)
        MfaStep.VERIFY_EMAIL -> VerifyEmailPage(state, viewModel, back)
        MfaStep.REAUTH -> PasswordPage(state, viewModel, back)
        MfaStep.REAUTH_CODE -> if (state.useBackupCode) {
            BackupCodePage(state, viewModel, back)
        } else {
            ReauthCodePage(state, viewModel, back, codePage)
        }
        MfaStep.ENROLL -> if (typingCode) {
            MfaCodePage(
                state = CodePageState(
                    title = str(R.string.py_type_the_code_it_shows),
                    line = str(R.string.py_step_2_of_3_its_in_your),
                    error = state.error,
                    code = state.code,
                    busy = state.busy,
                ),
                onBack = back,
                onCode = viewModel::onCode,
                onComplete = viewModel::confirmEnroll,
                memory = codePage,
            )
        } else {
            ConnectPage(state, back, onAdded = { typingCode = true })
        }
        MfaStep.CODES -> CodesPage(state, viewModel, back)
    }
}

/** Off: "Add a second key". On: how many backup codes are left, new ones, and turning it off. */
@Composable
private fun OverviewPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit) {
    // The second key: dragged up to its place, or sent there by the button. Both ask for the same thing.
    val key = remember { SecondKey() }
    val still = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    MfaStage(
        skyHeight = SKY_OVERVIEW,
        onBack = onBack,
        over = if (state.enrolled) null else { { SecondKeyLayer(key) } },
        sky = { if (state.enrolled) CodesRingArt(state.codeStatus?.remaining) else TwoKeysArt(key) },
    ) {
        StepTitle(str(if (state.enrolled) R.string.px_two_step_sign_in_is_on else R.string.px_add_a_second_key))
        Lead(str(if (state.enrolled) R.string.px_after_your_password_okiddo_asks else R.string.px_your_password_is_the_first))
        state.info?.let { InfoText(it) }
        state.error?.let { ErrorText(it) }
        if (state.enrolled) {
            BackupCodesCard(state.codeStatus)
            OkSoftButton(str(R.string.p_get_new_backup_codes), viewModel::startRegenerate)
            QuietButton(str(R.string.px_turn_it_off), viewModel::startDisable, danger = true)
        } else {
            SecondKeyRow(key, onPlaced = viewModel::startEnable)
            CupertinoPrimaryButton(
                text = str(R.string.px_turn_it_on),
                onClick = { scope.launch { key.place(still, then = viewModel::startEnable) } },
                enabled = !key.sent,
            )
        }
    }
}

@Composable
private fun VerifyEmailPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit) {
    MfaStage(skyHeight = SKY_EMAIL, onBack = onBack, centered = true, sky = { EnvelopeArt() }) {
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
            OkSoftButton(str(R.string.px_send_the_link_again), viewModel::sendVerificationEmail, enabled = !state.busy)
        } else {
            CupertinoPrimaryButton(
                text = str(R.string.p_send_verification_email),
                onClick = viewModel::sendVerificationEmail,
                enabled = !state.busy,
            )
        }
    }
}

/** The password again, before anything about two-step sign-in changes. */
@Composable
private fun PasswordPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit) {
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
        sky = { MarkArt(mood = mood) },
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
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(str(R.string.p_password))
            LhPasswordField(
                value = state.password,
                onValueChange = viewModel::onPassword,
                isError = state.error != null,
                onHiding = { hiding = it },
                onPeeking = { peeking = it },
            )
        }
        state.error?.let { ErrorText(it) }
        // The button turns into a circle with a spinner while the password is checked, as on Sign in.
        AuthButton(
            text = str(R.string.p_t_continue),
            enabled = state.password.isNotEmpty(),
            loading = state.busy,
            onClick = viewModel::submitReauth,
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

/** Lost the authenticator: one of the ten codes turns two-step sign-in off. */
@Composable
private fun BackupCodePage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit) {
    val mood = remember { MarkMood() }
    val typed = state.backupCode.length
    LaunchedEffect(typed) { if (typed > 0) mood.follow(typed * 2) else mood.rest() }
    LaunchedEffect(state.error) { if (state.error != null) mood.shake() }
    MfaStage(
        skyHeight = SKY_PASSWORD,
        onBack = onBack,
        typingSky = { TypingMarkArt(eyesClosed = false, mood = mood) },
        sky = { MarkArt(mood = mood) },
    ) {
        StepTitle(str(R.string.px_type_one_of_your_ten_codes))
        Lead(str(R.string.px_each_code_works_once))
        // The same ticket of ten places as on the sign-in page.
        CodeTicket(
            value = state.backupCode,
            onValueChange = viewModel::onBackupCode,
            isError = state.error != null,
            label = str(R.string.p_backup_code),
        )
        state.error?.let { ErrorText(it) }
        AuthNote(OkIcons.Key, NOTE_AMBER, str(R.string.px_this_turns_two_step_sign_in_off))
        CupertinoPrimaryButton(
            text = str(R.string.px_turn_it_off),
            onClick = viewModel::submitReauthCode,
            enabled = state.backupCode.isNotBlank() && !state.busy,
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
            ConnectCard(enrollment, showKey, copied, onFlip = { showKey = !showKey })
            Lead(str(R.string.py_is_that_app_on_this_phone), centered = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OkSoftButton(str(R.string.py_open_the_app), { openAuthenticator(context, enrollment.otpauthUrl) }, Modifier.weight(1f))
                OkSoftButton(
                    str(if (copied) R.string.qi_copied else R.string.py_copy_the_key),
                    {
                        showKey = true
                        copySensitive(context, str(R.string.p_t_2fa_key), enrollment.sharedKey)
                        copies++
                        OkToasts.show(str(R.string.py_key_copied))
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
private const val COPIED_STEP_MS = 60
private const val COPIED_TURN_MS = 250
private const val TICK_STEP_MS = 45
private const val TICK_POP_MS = 350
private val TICK_POP = CubicBezierEasing(0.3f, 2f, 0.45f, 1f)
private val COPIED_GREEN = Color(0xFF19A373)
private val NOTE_AMBER = Color(0xFFC77700)

private const val FLIP_MS = 650
private const val HALF_TURN = 180f
private const val FLIP_DEPTH = 12f
private val FLIP_EASING = CubicBezierEasing(0.35f, 1.35f, 0.45f, 1f)

/** The shine that runs down the QR code: one sweep, then a rest, over and over. */
private const val SHINE_MS = 3200
private const val SHINE_WAIT_MS = 1500
private const val SHINE_SWEEP = 0.55f
private val SHINE = Color(0xFF4FA6FF)

/** The QR code on its white card; a tap turns the card over to the setup key, and back. */
@Composable
private fun ColumnScope.ConnectCard(enrollment: TotpEnrollment, showKey: Boolean, copied: Boolean, onFlip: () -> Unit) {
    val said = str(if (showKey) R.string.py_setup_key_tap_to_see_the_qr_code else R.string.py_qr_code_tap_to_see_the_key)
    val still = rememberReducedMotion()
    val flip = tween<Float>(if (still) 0 else FLIP_MS, easing = FLIP_EASING)
    val turned by animateFloatAsState(if (showKey) 1f else 0f, flip, label = "connectCard")
    val back = turned > HALF
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .size(CONNECT_CARD)
            .graphicsLayer {
                // Past half-way the other face is drawn, turned the rest of the way so it reads the right way round.
                rotationY = (if (back) turned - 1f else turned) * HALF_TURN
                cameraDistance = FLIP_DEPTH * density
            }
            .clip(CARD)
            .background(AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onFlip)
            .semantics { contentDescription = said }
            .padding(14.dp),
    ) {
        if (back) {
            Text(str(R.string.py_setup_key), style = SMALL, color = AppTheme.colors.secondaryLabel)
            enrollment.sharedKey.chunked(KEY_GROUP).chunked(2).forEachIndexed { row, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    pair.forEachIndexed { col, group -> KeyGroup(group, copied, place = row * 2 + col) }
                }
            }
            Text(str(R.string.py_show_qr_code), style = SMALL, color = AppTheme.colors.accent)
        } else {
            // The code itself is always dark on white, so every scanner reads it.
            QrImage(content = enrollment.otpauthUrl, modifier = Modifier.size(170.dp).qrShine(still))
        }
    }
}

/** A thin blue line of light that sweeps down the code now and then. */
@Composable
private fun Modifier.qrShine(still: Boolean): Modifier {
    if (still) return this
    val sweep by rememberInfiniteTransition(label = "qrShine").animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(SHINE_MS, SHINE_WAIT_MS, LinearEasing), RepeatMode.Restart),
        label = "qrShineSweep",
    )
    return drawWithContent {
        drawContent()
        val along = sweep / SHINE_SWEEP
        if (along <= 1f) {
            val y = size.height * along
            drawLine(SHINE.copy(alpha = SHINE_ALPHA), Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
        }
    }
}

private const val SHINE_ALPHA = 0.8f
private const val COPIED_WASH = 0.16f
private const val HALF = 0.5f

/** Four letters of the setup key in their own box. Once [copied] it turns green, each box a little after the one before. */
@Composable
private fun KeyGroup(text: String, copied: Boolean, place: Int) {
    val shape = RoundedCornerShape(12.dp)
    val still = rememberReducedMotion()
    val green by animateFloatAsState(
        if (copied) 1f else 0f,
        tween(if (still) 0 else COPIED_TURN_MS, if (still || !copied) 0 else place * COPIED_STEP_MS),
        label = "keyCopied",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(76.dp)
            .height(32.dp)
            .clip(shape)
            .background(lerp(AppTheme.colors.groupedBackground, COPIED_GREEN, green * COPIED_WASH))
            .border(1.5.dp, lerp(AppTheme.colors.strongLine, COPIED_GREEN, green), shape),
    ) {
        Text(text, style = KEY_TEXT, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
}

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
private fun CodesPage(state: MfaUiState, viewModel: MfaViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val allCodes = state.backupCodes.joinToString("\n")
    // Copied: a tick pops on each box, one after another, and the button says so for a moment.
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
                        BackupCodeChip(c, Modifier.weight(1f).fallIn(row * 2 + col), copied, place = row * 2 + col)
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
        CupertinoPrimaryButton(text = str(R.string.p_ive_saved_them), onClick = viewModel::doneWithCodes)
    }
}

/** The name of a step, as the page's heading. */
@Composable
private fun StepTitle(text: String, centered: Boolean = false) {
    RisingLetters(
        text,
        style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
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
        style = OkType.body,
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

/** One backup code in its own box, so ten of them read as ten. Once [copied] a green tick pops on its corner. */
@Composable
private fun BackupCodeChip(code: String, modifier: Modifier = Modifier, copied: Boolean = false, place: Int = 0) {
    val shape = RoundedCornerShape(12.dp)
    val still = rememberReducedMotion()
    val tick by animateFloatAsState(
        if (copied) 1f else 0f,
        if (still || !copied) tween(0) else tween(TICK_POP_MS, place * TICK_STEP_MS, TICK_POP),
        label = "codeCopied",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(AppTheme.colors.card)
            .border(1.5.dp, AppTheme.colors.strongLine, shape),
    ) {
        Text(
            code,
            style = OkType.label.copy(fontSize = 15.5.sp, lineHeight = 16.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
        if (tick > 0f) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .size(18.dp)
                    .graphicsLayer {
                        scaleX = tick
                        scaleY = tick
                    }
                    .clip(CircleShape)
                    .background(COPIED_GREEN),
            ) {
                Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}

private val CONNECT_CARD = 206.dp
private val CARD = RoundedCornerShape(26.dp)
private val SMALL = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp)
private val KEY_TEXT = OkType.label.copy(fontSize = 15.sp, lineHeight = 16.sp)

/** The setup key is read in groups of four. */
private const val KEY_GROUP = 4
