package com.shahaabapps.watchdog.feature.guide

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.components.dashReveal
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseColors
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

// ---- Index ----------------------------------------------------------------------

/**
 * The guide's index ("App guide"): search plus every chapter grouped by section.
 * With [showCover] (first launch) a full-navy cover comes first.
 */
@Composable
fun AppGuideIndexScreen(
    showCover: Boolean,
    onOpenChapter: (String) -> Unit,
    onBack: () -> Unit,
    /** The coach-mark walk-through over the real screens, offered from here. */
    onStartWalkthrough: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val prefs = remember { AppGuidePrefs(context) }
    // Leaving the guide in any way (back, close, finishing) counts as having seen it.
    DisposableEffect(Unit) { onDispose { prefs.markSeen() } }

    var coverVisible by rememberSaveable { mutableStateOf(showCover) }
    val firstChapter = AppGuideContent.chapters.first().id
    if (coverVisible) {
        LighthouseType {
            GuideHeroPage(
                eyebrow = GuideWords.of("APP GUIDE"),
                headline = GuideWords.of("Every screen,\nexplained."),
                subtitle = GuideWords.fill("{1} short chapters", AppGuideContent.chapters.size),
                primaryText = GuideWords.of("Read all chapters"),
                onPrimary = { coverVisible = false; onOpenChapter(firstChapter) },
                secondaryText = GuideWords.of("Browse chapters"),
                onSecondary = { coverVisible = false },
                onClose = onBack,
            )
        }
        return
    }

    // Re-read each time the index comes back into view, so new ticks show up.
    val opened = remember { prefs.openedChapters() }
    var query by rememberSaveable { mutableStateOf("") }
    // Edge-to-edge: keep the last results above the keyboard while searching.
    val bottomInset = maxOf(
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        WindowInsets.ime.asPaddingValues().calculateBottomPadding(),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
        ) {
            OkRoundButton(OkIcons.Back, GuideWords.of("Back"), onBack)
            Text(
                GuideWords.of("App guide"),
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 12.dp).semantics { heading() },
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.lg,
                end = Spacing.lg,
                top = Spacing.sm,
                bottom = Spacing.xl + bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "search") {
                CupertinoTextField(value = query, onValueChange = { query = it }, placeholder = GuideWords.of("Search the guide"))
            }
            if (query.isBlank()) {
                item(key = "tour") {
                    TourCard(onClick = { onOpenChapter(firstChapter) }, modifier = Modifier.dashReveal())
                }
                if (onStartWalkthrough != null) {
                    item(key = "walkthrough") {
                        TextButton(onClick = onStartWalkthrough) {
                            Text(
                                GuideWords.of("Or show me on the real screens"),
                                color = AppTheme.colors.accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                AppGuideContent.sections.forEachIndexed { si, section ->
                    item(key = section.label) {
                        GuideSectionBlock(
                            label = section.label,
                            rows = section.chapterIds.mapNotNull { id -> AppGuideContent.chapter(id)?.let { it to it.tagline } },
                            opened = opened,
                            onOpen = onOpenChapter,
                            modifier = Modifier.dashReveal(delayMillis = (si + 1) * 40),
                            tiles = true,
                        )
                    }
                }
            } else {
                val results = searchGuide(query)
                item(key = "results") {
                    if (results.isEmpty()) {
                        Text(
                            GuideWords.fill(
                                "Nothing in the guide matches “{1}”. Try a screen name such as Map or Focus.",
                                query.trim(),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.colors.secondaryLabel,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
                        )
                    } else {
                        GuideSectionBlock(
                            label = if (results.size == 1) GuideWords.of("1 chapter") else GuideWords.fill("{1} chapters", results.size),
                            rows = results,
                            opened = opened,
                            onOpen = onOpenChapter,
                        )
                    }
                }
            }
        }
    }
}

/** The navy "Read all chapters" card at the top of the index, styled like Home's banners. */
@Composable
private fun TourCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(LighthouseColors.NavyDeep)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = 14.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_okiddo_mark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(48.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(GuideWords.of("Read all chapters"), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                GuideWords.fill("{1} short chapters, start to finish", AppGuideContent.chapters.size),
                color = LighthouseColors.Subtitle,
                fontSize = 13.sp,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp).clip(CircleShape).background(AppTheme.colors.gold),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = AppTheme.colors.onGold,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** A DashSection-style uppercase label above one card of chapter rows. */
@Composable
private fun GuideSectionBlock(
    label: String,
    rows: List<Pair<GuideChapter, String>>,
    opened: Set<String>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Two tiles to a row (the index) rather than a list (search results, which show the matching line). */
    tiles: Boolean = false,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        GuideSectionLabel(label)
        if (tiles) {
            rows.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (chapter, _) ->
                        GuideChapterTile(chapter, chapter.id in opened, { onOpen(chapter.id) }, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else CupertinoCard {
            rows.forEachIndexed { i, (chapter, subtitle) ->
                GuideChapterRow(
                    chapter = chapter,
                    subtitle = subtitle,
                    opened = chapter.id in opened,
                    showDivider = i < rows.lastIndex,
                    onClick = { onOpen(chapter.id) },
                )
            }
        }
    }
}

/** One chapter as a tile: its icon, title, how many steps, and a tick once read. */
@Composable
private fun GuideChapterTile(chapter: GuideChapter, opened: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .softShadow(8.dp, Shapes.tile)
            .clip(Shapes.tile)
            .background(AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 112.dp)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(chapter.icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.weight(1f))
            if (opened) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = GuideWords.of("Read"),
                    tint = AppTheme.colors.success,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            chapter.title,
            style = OkType.label,
            fontWeight = OkWeight.Label,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(GuideWords.fill("{1} steps", chapter.steps.size), style = OkType.small, color = AppTheme.colors.secondaryLabel)
    }
}

/** Uppercase accent section label, the same as Home's DashSection titles. */
@Composable
internal fun GuideSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = AppTheme.colors.accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        modifier = modifier.padding(start = Spacing.xs).semantics { heading() },
    )
}

/**
 * One chapter on the index, laid out like a CupertinoListRow: a tinted icon
 * circle, title and tagline, then a read tick, the step count and a chevron.
 */
@Composable
private fun GuideChapterRow(
    chapter: GuideChapter,
    subtitle: String,
    opened: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.rowMinHeight)
                .padding(vertical = 10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(AppTheme.colors.accent.copy(alpha = 0.12f)),
            ) {
                Icon(chapter.icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(20.dp))
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            ) {
                Text(
                    chapter.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (opened) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = GuideWords.of("Read"),
                    tint = AppTheme.colors.success,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                GuideWords.fill("{1} steps", chapter.steps.size),
                style = MaterialTheme.typography.labelMedium,
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
            )
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = AppTheme.colors.secondaryLabel,
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(start = 52.dp))
        }
    }
}
