package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked

/**
 * A section's heading: a short bold line in the page's own ink, written as a sentence.
 * It starts at the page's edge, level with the cards under it, and sits in the middle
 * of a 42 dp row, as the design's headings do; the page's own gap comes above and below.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(contentAlignment = Alignment.CenterStart, modifier = modifier.heightIn(min = 42.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.tracked(TITLE_TRACKING),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            lineHeight = 25.sp,
            fontWeight = OkWeight.Title,
        )
    }
}

/** The design draws its titles a little tight. */
private const val TITLE_TRACKING = -0.028f
