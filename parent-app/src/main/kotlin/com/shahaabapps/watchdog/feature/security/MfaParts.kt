package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.shahaabapps.core.firebase.auth.BackupCodeStatus
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

// Small pieces of the two-factor screen.

/** Overview card: how many backup codes are left, and a way to get a new set. */
@Composable
internal fun BackupCodesCard(status: BackupCodeStatus?, onRegenerate: () -> Unit) {
    CupertinoCard {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(str(R.string.p_backup_codes), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
            val (text, warn) = when {
                status == null -> str(R.string.p_checking) to false
                status.remaining == 0 -> str(R.string.p_you_have_no_backup_codes_get_some) to true
                status.remaining <= 3 -> str(R.string.p_x_of_x_left_get_a_new_set_soon, status.remaining, status.total) to true
                else -> str(R.string.p_x_of_x_left_each_one_signs_you_in, status.remaining, status.total) to false
            }
            Text(
                text,
                style = OkType.body,
                color = if (warn) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
            )
            TextLink(str(R.string.p_get_new_backup_codes), onRegenerate)
        }
    }
}

@Composable
internal fun TextLink(text: String, onClick: () -> Unit) =
    Text(
        text,
        style = OkType.body,
        color = AppTheme.colors.accent,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = Spacing.sm),
    )

@Composable
internal fun InfoText(text: String) =
    Text(text, style = OkType.body, color = AppTheme.colors.success, fontWeight = FontWeight.SemiBold)

@Composable
internal fun ErrorText(text: String) =
    Text(text, style = OkType.body, color = AppTheme.colors.destructive)

@Composable
internal fun CancelLink(onClick: () -> Unit) =
    Text(
        str(R.string.p_cancel),
        style = OkType.body,
        color = AppTheme.colors.secondaryLabel,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(Spacing.sm),
    )
