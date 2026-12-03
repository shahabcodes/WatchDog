package com.shahaabapps.shield.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme

/** The action on a Protection setup row ("Turn on", "Allow", "Open"), shaped as a button. */
@Composable
fun SetupActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = AppTheme.colors.accent.copy(alpha = 0.14f),
            contentColor = AppTheme.colors.accent,
        ),
        modifier = modifier.heightIn(min = 36.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
