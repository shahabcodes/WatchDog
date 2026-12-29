package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.OtpInput

@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = str(R.string.p_change_password), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.step) {
                ChangePasswordStep.FORM -> {
                    OkField(str(R.string.p_current_password), state.current, viewModel::onCurrent, password = true)
                    BrandBox()
                    OkField(
                        str(R.string.p_new_password), state.newPassword, viewModel::onNew,
                        password = true, isError = state.newProblem != null,
                    )
                    PasswordChips(state.newPassword, state.newProblem)
                    OkField(
                        str(R.string.p_new_password_again), state.confirm, viewModel::onConfirm,
                        password = true, isError = state.mismatch,
                    )
                    if (state.mismatch) {
                        Text(str(R.string.p_passwords_dont_match), style = OkType.small, color = AppTheme.colors.destructive)
                    }
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    CupertinoPrimaryButton(
                        text = if (state.busy) str(R.string.p_changing) else str(R.string.p_change_password),
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                    )
                }

                ChangePasswordStep.CODE -> {
                    Text(str(R.string.p_enter_your_6_digit_code), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_its_in_your_authenticator_app),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    OtpInput(
                        value = state.code,
                        onValueChange = viewModel::onCode,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    CupertinoPrimaryButton(
                        text = str(R.string.p_t_continue),
                        onClick = viewModel::submitCode,
                        enabled = state.code.length == 6 && !state.busy,
                    )
                }

                ChangePasswordStep.DONE -> {
                    Text(str(R.string.p_password_changed), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_use_your_new_password_next_time),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    CupertinoPrimaryButton(text = str(R.string.p_done), onClick = onBack)
                }
            }
        }
    }
}

/** The Okiddo mark on its blue square, between the old password and the new one. */
@Composable
private fun BrandBox() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 132.dp, height = 120.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(BRAND_BLUES)),
        ) {
            Image(painterResource(R.drawable.ic_okiddo_mark), contentDescription = null, modifier = Modifier.size(84.dp))
        }
    }
}

/**
 * What the new password still needs, in words, then the rules as chips that turn
 * green as they are met. The first three are the rule; the last two make it stronger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PasswordChips(password: String, problem: String?) {
    val met = listOf(
        password.length >= PasswordRule.MIN_LENGTH,
        password.any { it.isLowerCase() },
        password.any { it.isDigit() },
        password.any { it.isUpperCase() },
        password.any { !it.isLetterOrDigit() },
    )
    val names = listOf(
        str(R.string.px_pw_x_characters, PasswordRule.MIN_LENGTH.toString()),
        str(R.string.px_pw_small_letter),
        str(R.string.px_pw_number),
        str(R.string.px_pw_capital_letter),
        str(R.string.px_pw_symbol),
    )
    val says = when {
        password.isEmpty() -> PasswordRule.HINT
        problem != null -> problem
        met.all { it } -> str(R.string.px_pw_very_strong)
        met.count { it } == met.size - 1 -> str(R.string.px_pw_strong)
        else -> str(R.string.px_pw_good)
    }
    val good = AppTheme.colors.success
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            says,
            style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            color = when {
                problem != null -> AppTheme.colors.destructive
                password.isNotEmpty() -> good
                else -> MaterialTheme.colorScheme.onBackground
            },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            names.forEachIndexed { i, name ->
                val on = met[i]
                val extra = i >= REQUIRED_RULES
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RULE_CHIP)
                        .background(if (on) good else if (extra) Color.Transparent else AppTheme.colors.soft)
                        .then(if (!on && extra) Modifier.border(1.5.dp, AppTheme.colors.strongLine, RULE_CHIP) else Modifier)
                        .padding(horizontal = 12.dp),
                ) {
                    if (on) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(
                        name,
                        style = OkType.small.copy(fontWeight = FontWeight.SemiBold),
                        color = if (on) Color.White else AppTheme.colors.secondaryLabel,
                    )
                }
            }
        }
    }
}

/** The rules a password must meet; the ones after them only make it stronger. */
private const val REQUIRED_RULES = 3
private val RULE_CHIP = RoundedCornerShape(11.dp)
private val BRAND_BLUES = listOf(Color(0xFF1F5FE6), Color(0xFF3B82F6), Color(0xFF7CC6FF))
