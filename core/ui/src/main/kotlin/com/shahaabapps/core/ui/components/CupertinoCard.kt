package com.shahaabapps.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/**
 * A rounded, softly elevated content card — friendly, pastel-era styling.
 */
@Composable
fun CupertinoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = AppTheme.colors.card,
        tonalElevation = 0.dp,
        // Light: a white card on the pale page needs no edge, only a soft lift.
        // Dark: no shadow shows, so the thin edge stays.
        shadowElevation = if (AppTheme.colors.dark) 0.dp else 2.dp,
        border = if (AppTheme.colors.dark) BorderStroke(1.dp, AppTheme.colors.cardBorder) else null,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) { content() }
    }
}
