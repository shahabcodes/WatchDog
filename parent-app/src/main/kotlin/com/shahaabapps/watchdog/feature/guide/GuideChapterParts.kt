package com.shahaabapps.watchdog.feature.guide

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/** The "→" path as accent pills with chevrons between, wrapping on narrow screens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WhereToFind(path: String) {
    val parts = whereToFindParts(path)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = GuideWords.fill("Where to find it: {1}", parts.joinToString(GuideWords.of(", then ")))
            },
    ) {
        parts.forEachIndexed { i, part ->
            if (i > 0) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.size(16.dp).align(Alignment.CenterVertically),
                )
            }
            Text(
                part,
                style = MaterialTheme.typography.labelMedium,
                color = AppTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AppTheme.colors.accent.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** A numbered step: gold number badge, title, and body with on-screen labels in accent. */
@Composable
internal fun StepCard(number: Int, step: GuideStep, childName: String?, modifier: Modifier = Modifier) {
    CupertinoCard(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.gold)
                    .clearAndSetSemantics { contentDescription = GuideWords.fill("Step {1}", number) },
            ) {
                Text("$number", color = AppTheme.colors.onGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    AppGuideContent.personalise(step.title, childName),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    rememberQuotedLabels(AppGuideContent.personalise(step.body, childName)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}

/** The "GOOD TO KNOW" tip: accent-tinted card with a lightbulb. */
@Composable
internal fun TipCard(text: String, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AppTheme.colors.accent.copy(alpha = 0.10f))
            .padding(Spacing.md),
    ) {
        Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                GuideWords.of("GOOD TO KNOW"),
                color = AppTheme.colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )
            Text(
                rememberQuotedLabels(text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Shows "quoted" on-screen labels as accent SemiBold spans without the quote marks,
 * so they read exactly as the button or title does in the app.
 */
@Composable
private fun rememberQuotedLabels(text: String): AnnotatedString {
    val accent = AppTheme.colors.accent
    return remember(text, accent) {
        buildAnnotatedString {
            quotedLabelParts(text).forEach { (part, label) ->
                if (label) {
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(part) }
                } else {
                    append(part)
                }
            }
        }
    }
}

/** 6dp page dots: accent for the current chapter, separator for the rest. */
@Composable
internal fun PageDots(count: Int, current: Int, reduced: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = GuideWords.fill("Chapter {1} of {2}", current + 1, count) },
    ) {
        repeat(count) { i ->
            val color by animateColorAsState(
                if (i == current) AppTheme.colors.accent else AppTheme.colors.separator,
                animationSpec = if (reduced) tween(0) else tween(200),
                label = "guideDot",
            )
            Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        }
    }
}

/** Bottom sheet listing every chapter by section, to jump straight to one. */
@Composable
internal fun AllChaptersSheet(current: Int, opened: Set<String>, onPick: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            GuideWords.of("All chapters"),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = Spacing.xs).semantics { heading() },
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppGuideContent.sections.forEach { section ->
                item(key = "label-${section.label}") {
                    GuideSectionLabel(section.label, Modifier.padding(top = Spacing.sm, bottom = Spacing.xs))
                }
                section.chapterIds.forEach { id ->
                    val index = AppGuideContent.indexOf(id)
                    val chapter = AppGuideContent.chapter(id) ?: return@forEach
                    item(key = id) {
                        val selected = index == current
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) AppTheme.colors.accent.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable(role = Role.Button) { onPick(index) }
                                .heightIn(min = Spacing.rowMinHeight)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) AppTheme.colors.gold else AppTheme.colors.accent.copy(alpha = 0.12f)),
                            ) {
                                Text(
                                    "${index + 1}",
                                    color = if (selected) AppTheme.colors.onGold else AppTheme.colors.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                chapter.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            )
                            if (chapter.id in opened) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = GuideWords.of("Read"),
                                    tint = AppTheme.colors.success,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
