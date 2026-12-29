package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing

/**
 * A section's heading: a short bold line in the page's own ink, written as a sentence.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        fontWeight = OkWeight.Title,
        modifier = modifier.padding(start = Spacing.xs, top = 18.dp, bottom = Spacing.sm),
    )
}
