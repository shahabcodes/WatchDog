package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.OkType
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
            AuthScreen(onBack = { showWelcome = true }, viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var agreed by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AUTH_SKY)
            .imePadding(),
    ) {
        // Navy header.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(BorderStroke(1.5.dp, NAVY_BORDER), CircleShape)
                        .clickable {
                            if (state.mode == AuthMode.FORGOT) viewModel.setMode(AuthMode.SIGN_IN) else onBack()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = str(R.string.p_back),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            // The mark, centred under the back button; it steps aside for the keyboard so the form has room.
            if (!WindowInsets.isImeVisible) {
                BrandMark(size = 84.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }

        // White sheet.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    when (state.mode) {
                        AuthMode.SIGN_IN -> str(R.string.p_welcome_back)
                        AuthMode.SIGN_UP -> str(R.string.p_create_an_account)
                        AuthMode.FORGOT -> str(R.string.p_reset_password)
                    },
                    style = OkType.sheetTitle,
                    color = TITLE_INK,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    when (state.mode) {
                        AuthMode.SIGN_IN -> str(R.string.p_sign_in_to_check_in_on_your_family)
                        AuthMode.SIGN_UP -> str(R.string.p_one_account_per_parent_your)
                        AuthMode.FORGOT -> str(R.string.p_well_email_you_a_secure_reset_link)
                    },
                    fontSize = 15.sp,
                    color = LABEL,
                )
            }
            // Two-factor step: shown after a correct password when the account has an
            // authenticator app enrolled.
            if (state.mfaRequired) {
                MfaStep(state, viewModel)
                return@Column
            }

            val forgotSent = state.isForgot && state.infoMessage != null
            if (!forgotSent) {
                FieldLabel(str(R.string.p_email))
                LhField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    placeholder = "you@example.com",
                    keyboardType = KeyboardType.Email,
                )
                if (state.emailInvalid) {
                    Text(str(R.string.p_enter_a_valid_email_like_you), color = Color(0xFFC1362B), fontSize = 12.sp)
                }
            }

            AnimatedVisibility(!state.isForgot, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(str(R.string.p_password))
                    LhPasswordField(value = state.password, onValueChange = viewModel::onPasswordChange, placeholder = str(
                        R.string.p_your_password,
                    ))
                    if (state.isSignUp) PasswordStrength(state.password)
                }
            }

            AnimatedVisibility(state.isSignUp, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(str(R.string.p_confirm_password))
                    LhPasswordField(
                        value = state.confirmPassword,
                        onValueChange = viewModel::onConfirmPasswordChange,
                        placeholder = str(R.string.p_re_enter_your_password),
                        isError = state.passwordsMismatch,
                    )
                    if (state.passwordsMismatch) {
                        Text(str(R.string.p_passwords_dont_match), color = Color(0xFFC1362B), fontSize = 12.sp)
                    }
                }
            }

            // Forgot link on sign in.
            if (state.mode == AuthMode.SIGN_IN) {
                Text(
                    str(R.string.p_forgot_password),
                    color = NAVY,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable { viewModel.setMode(AuthMode.FORGOT) },
                )
            }

            // Terms on sign up.
            if (state.isSignUp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // The whole line ticks the box, not just the small square.
                    modifier = Modifier.toggleable(value = agreed, role = Role.Checkbox, onValueChange = { agreed = it }),
                ) {
                    Checkbox(
                        checked = agreed,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = NAVY),
                    )
                    Text(
                        str(R.string.p_im_the_parent_or_guardian_and),
                        color = LABEL,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            state.errorMessage?.let {
                Text(it, color = Color(0xFFC1362B), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (forgotSent) {
                // "Check your inbox" confirmation card.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFEEF1F8))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, tint = NAVY, modifier = Modifier.size(56.dp))
                    Text(str(R.string.p_check_your_inbox), color = NAVY, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        state.infoMessage ?: str(R.string.p_if_an_account_exists_for_that),
                        color = LABEL,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                state.infoMessage?.let {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE4F1EA))
                            .padding(14.dp),
                    ) {
                        Text(it, color = Color(0xFF145C3B), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (!forgotSent) {
                val canSubmit = state.canSubmit && (!state.isSignUp || agreed)
                AuthButton(
                    text = when (state.mode) {
                        AuthMode.SIGN_IN -> str(R.string.p_sign_in)
                        AuthMode.SIGN_UP -> str(R.string.p_create_account)
                        AuthMode.FORGOT -> str(R.string.p_send_reset_link)
                    },
                    enabled = canSubmit,
                    loading = state.isSubmitting,
                    onClick = viewModel::submit,
                )
            }

            Spacer(Modifier.weight(1f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                when (state.mode) {
                    AuthMode.SIGN_IN -> {
                        Text(str(R.string.p_new_to_okiddo), color = LABEL, fontSize = 15.sp)
                        Text(str(R.string.p_create_an_account), color = NAVY, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { viewModel.setMode(AuthMode.SIGN_UP) })
                    }
                    else -> {
                        Text(str(R.string.p_already_have_an_account), color = LABEL, fontSize = 15.sp)
                        Text(str(R.string.p_sign_in), color = NAVY, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { viewModel.setMode(AuthMode.SIGN_IN) })
                    }
                }
            }
        }
    }
}
