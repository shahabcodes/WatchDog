package com.shahaabapps.watchdog.feature.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight

/** A step: its number on a blue square, its title, and what to do in grey with the labels on the screen a little firmer. */
@Composable
internal fun GuideStepRow(number: Int, step: GuideStep, childName: String?, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.colors.primary)
                .clearAndSetSemantics { contentDescription = GuideWords.fill("Step {1}", number) },
        ) {
            Text("$number", style = STEP_NUMBER, color = AppTheme.colors.onPrimary)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                AppGuideContent.personalise(step.title, childName),
                style = STEP_TITLE,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                rememberQuotedLabels(AppGuideContent.personalise(step.body, childName)),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

/** What is good to know about the chapter, on a pale card. */
@Composable
internal fun GuideTip(text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(OkIcons.Star, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
        Text(
            rememberQuotedLabels(text),
            style = OkType.small,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Shows "quoted" on-screen labels a little firmer and without the quote marks,
 * so they read exactly as the button or title does in the app.
 */
@Composable
private fun rememberQuotedLabels(text: String): AnnotatedString {
    val ink = MaterialTheme.colorScheme.onSurface
    return remember(text, ink) {
        buildAnnotatedString {
            quotedLabelParts(text).forEach { (part, label) ->
                if (label) {
                    withStyle(SpanStyle(color = ink, fontWeight = OkWeight.Mid)) { append(part) }
                } else {
                    append(part)
                }
            }
        }
    }
}

private val STEP_NUMBER = OkType.label.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = OkWeight.Title)
private val STEP_TITLE = OkType.label.copy(fontSize = 17.sp, lineHeight = 22.sp)
