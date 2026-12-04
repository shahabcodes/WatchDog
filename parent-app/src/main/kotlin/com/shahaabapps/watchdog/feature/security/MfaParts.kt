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
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

// Small pieces of the two-factor screen.

/** Overview card: how many backup codes are left, and a way to get a new set. */
@Composable
internal fun BackupCodesCard(status: BackupCodeStatus?, onRegenerate: () -> Unit) {
    CupertinoCard {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Backup codes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val (text, warn) = when {
                status == null -> "Checking…" to false
                status.remaining == 0 -> "You have no backup codes. Get some, so you can still sign in if you lose your phone." to true
                status.remaining <= 3 -> "${status.remaining} of ${status.total} left. Get a new set soon." to true
                else -> "${status.remaining} of ${status.total} left. Each one signs you in once if you lose your authenticator." to false
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (warn) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
            )
            TextLink("Get new backup codes", onRegenerate)
        }
    }
}

@Composable
internal fun TextLink(text: String, onClick: () -> Unit) =
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = AppTheme.colors.accent,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = Spacing.sm),
    )

@Composable
internal fun InfoText(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.success, fontWeight = FontWeight.SemiBold)

@Composable
internal fun ErrorText(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.destructive)

@Composable
internal fun CancelLink(onClick: () -> Unit) =
    Text(
        "Cancel",
        style = MaterialTheme.typography.bodyMedium,
        color = AppTheme.colors.secondaryLabel,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(Spacing.sm),
    )
