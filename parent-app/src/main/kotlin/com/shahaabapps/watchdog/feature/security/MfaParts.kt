package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.firebase.auth.BackupCodeStatus
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R

// Small pieces of the two-factor screen.

/** How many backup codes are left: the number, large, and what to do about it. Red once few are left. */
@Composable
internal fun BackupCodesCard(status: BackupCodeStatus?) {
    val warn = status != null && status.remaining <= FEW_CODES
    val line = when {
        status == null -> str(R.string.p_checking)
        status.remaining == 0 -> str(R.string.px_get_some_so_you_can_still_sign_in)
        warn -> str(R.string.px_get_a_new_set_soon)
        else -> str(R.string.px_each_one_signs_you_in_once_if)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(15.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.tile)
            .background(AppTheme.colors.card)
            .padding(horizontal = 18.dp, vertical = 13.dp),
    ) {
        // Nothing is shown as a number until the count has loaded.
        if (status != null) {
            Text(
                status.remaining.toString(),
                style = OkType.bigNumber.copy(fontSize = 42.sp, lineHeight = 42.sp),
                color = if (warn) AppTheme.colors.destructive else AppTheme.colors.accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 52.dp),
            )
        }
        Column {
            Text(str(R.string.px_backup_codes_left), style = OkType.label, color = MaterialTheme.colorScheme.onBackground)
            Text(
                line,
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                color = if (warn) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
            )
        }
    }
}

/** At this many backup codes or fewer, the card asks for a new set. */
private const val FEW_CODES = 3

/** A quiet full-width button with no fill: "Turn it off" in red, "Use a backup code" in second text. */
@Composable
internal fun QuietButton(text: String, onClick: () -> Unit, danger: Boolean = false) {
    Text(
        text,
        style = OkType.button.copy(fontSize = 17.sp),
        color = if (danger) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.secondButton)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .wrapContentHeight(),
    )
}

@Composable
internal fun InfoText(text: String) =
    Text(text, style = OkType.body, color = AppTheme.colors.success, fontWeight = FontWeight.SemiBold)

@Composable
internal fun ErrorText(text: String) =
    Text(text, style = OkType.body, color = AppTheme.colors.destructive)
