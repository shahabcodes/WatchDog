package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.TOTP_CODE_LENGTH
import com.shahaabapps.watchdog.ui.shell.FamilyGroup
import com.shahaabapps.watchdog.ui.shell.PinnedPage

@Composable
fun DeleteAccountScreen(
    onBack: () -> Unit,
    viewModel: DeleteAccountViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.step == DeleteAccountStep.CODE) {
        DeleteCodePage(state, viewModel, onBack)
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = str(R.string.p_delete_account), onBack = onBack)
        // The red button stays at the foot of the page, under the fields.
        PinnedPage(
            bottom = {
                OkDangerButton(
                    text = if (state.busy) str(R.string.p_deleting) else str(R.string.p_delete_my_account),
                    onClick = viewModel::submit,
                    enabled = state.canSubmit,
                )
            },
        ) {
            Text(
                str(R.string.p_this_cant_be_undone),
                style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.px_your_account_your_sign_in_and),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
            )
            // What happens to each child, said once for each case.
            FamilyGroup {
                FateRow(
                    ChildCharacter.EMMA, CORAL_GROUND,
                    str(R.string.px_children_only_you_look_after), str(R.string.px_deleted_too_with_rules_history),
                )
                FateRow(
                    ChildCharacter.LEO, BLUE_GROUND,
                    str(R.string.px_children_another_parent_also), str(R.string.px_they_stay_with_that_parent),
                )
            }
            OkField(str(R.string.p_your_password), state.password, viewModel::onPassword, password = true)
            OkField(str(R.string.p_type_x_to_confirm, DeleteAccount.WORD), state.typed, viewModel::onTyped)
            state.error?.let {
                Text(it, style = OkType.body, color = AppTheme.colors.destructive)
            }
        }
    }
}

/**
 * The six numbers, when two-step sign-in is on: the same page as at sign-in, but the last number sends
 * nothing by itself. The account is only deleted by the red button.
 */
@Composable
private fun DeleteCodePage(state: DeleteAccountUiState, viewModel: DeleteAccountViewModel, onBack: () -> Unit) {
    MfaCodePage(
        state = CodePageState(
            title = str(R.string.p_enter_your_6_digit_code),
            line = str(R.string.p_its_in_your_authenticator_app),
            error = state.error,
            code = state.code,
            busy = state.busy,
        ),
        onBack = onBack,
        onCode = viewModel::onCode,
        onComplete = {},
        below = {
            OkDangerButton(
                text = if (state.busy) str(R.string.p_deleting) else str(R.string.p_delete_my_account),
                onClick = viewModel::submitCode,
                // The boxes of a code that was not taken are empty again: a new one is typed first.
                enabled = state.code.length == TOTP_CODE_LENGTH && !state.busy && state.error == null,
            )
        },
    )
}

/** What happens to one kind of child: a face standing for them, a title and a line. The faces are nobody's in the family. */
@Composable
private fun FateRow(face: ChildCharacter, ground: Color, title: String, line: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
    ) {
        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.size(FACE).clip(CircleShape).background(ground)) {
            // A little larger than the circle, so the head fills it, as the children's own faces are drawn.
            Image(
                painter = painterResource(face.picture),
                contentDescription = null,
                modifier = Modifier.requiredSize(FACE * FACE_IN_CIRCLE).offset(y = FACE * FACE_DROP),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp), color = MaterialTheme.colorScheme.onBackground)
            Text(
                line,
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

private val FACE = 44.dp
private const val FACE_IN_CIRCLE = 1.16f
private const val FACE_DROP = 0.03f
private val CORAL_GROUND = Color(0xFFFFC9BD)
private val BLUE_GROUND = Color(0xFFB9D6FF)
