package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.theme.AppFonts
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
            AuthScreen(onBack = { showWelcome = true }, viewModel = viewModel)
        }
    }
}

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
            .background(NAVY_DEEP)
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
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                // Lighthouse mark on the sign-in screen.
                if (state.mode == AuthMode.SIGN_IN) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(NAVY),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_lighthouse),
                            contentDescription = "Watch Dog",
                            modifier = Modifier.size(54.dp),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when (state.mode) {
                        AuthMode.SIGN_IN -> "Welcome back"
                        AuthMode.SIGN_UP -> "Light the way"
                        AuthMode.FORGOT -> "Reset password"
                    },
                    fontFamily = AppFonts.lighthouse,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.7).sp,
                    color = Color.White,
                )
                Text(
                    when (state.mode) {
                        AuthMode.SIGN_IN -> "Sign in to check in on your family."
                        AuthMode.SIGN_UP -> "Create your parent account. Your children won't need one."
                        AuthMode.FORGOT -> "We'll email you a secure reset link."
                    },
                    fontSize = 15.sp,
                    color = SUBTITLE,
                )
            }
        }

        // White sheet.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Two-factor step: shown after a correct password when the account has an
            // authenticator app enrolled.
            if (state.mfaRequired) {
                MfaStep(state, viewModel)
                return@Column
            }

            val forgotSent = state.isForgot && state.infoMessage != null
            if (!forgotSent) {
                FieldLabel("Email")
                LhField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    placeholder = "you@example.com",
                    keyboardType = KeyboardType.Email,
                )
                if (state.emailInvalid) {
                    Text("Enter a valid email, like you@example.com", color = Color(0xFFC1362B), fontSize = 12.sp)
                }
            }

            AnimatedVisibility(!state.isForgot, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel("Password")
                    LhPasswordField(value = state.password, onValueChange = viewModel::onPasswordChange, placeholder = "Your password")
                    if (state.isSignUp) PasswordStrength(state.password)
                }
            }

            AnimatedVisibility(state.isSignUp, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel("Confirm password")
                    LhPasswordField(
                        value = state.confirmPassword,
                        onValueChange = viewModel::onConfirmPasswordChange,
                        placeholder = "Re-enter your password",
                        isError = state.passwordsMismatch,
                    )
                    if (state.passwordsMismatch) {
                        Text("Passwords don't match", color = Color(0xFFC1362B), fontSize = 12.sp)
                    }
                }
            }

            // Forgot link on sign in.
            if (state.mode == AuthMode.SIGN_IN) {
                Text(
                    "Forgot password?",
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
                        "I'm the parent or guardian and agree to the Terms and Privacy Policy.",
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
                    Text("Check your inbox", color = NAVY, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        state.infoMessage ?: "If an account exists for that email, a reset link is on its way.",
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
                GoldButton(
                    text = when (state.mode) {
                        AuthMode.SIGN_IN -> "Sign in"
                        AuthMode.SIGN_UP -> "Create account"
                        AuthMode.FORGOT -> "Send reset link"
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
                        Text("New to Watch Dog? ", color = LABEL, fontSize = 15.sp)
                        Text("Create an account", color = NAVY, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { viewModel.setMode(AuthMode.SIGN_UP) })
                    }
                    else -> {
                        Text("Already have an account? ", color = LABEL, fontSize = 15.sp)
                        Text("Sign in", color = NAVY, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { viewModel.setMode(AuthMode.SIGN_IN) })
                    }
                }
            }
        }
    }
}
