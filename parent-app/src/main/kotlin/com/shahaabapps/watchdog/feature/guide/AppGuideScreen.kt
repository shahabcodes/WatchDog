package com.shahaabapps.watchdog.feature.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.dashReveal
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.hueOf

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
    if (coverVisible) {
        LighthouseType {
            GuideHeroPage(
                eyebrow = GuideWords.of("APP GUIDE"),
                headline = GuideWords.of("Every screen,\nexplained."),
                subtitle = GuideWords.fill("{1} short chapters", AppGuideContent.chapters.size),
                primaryText = GuideWords.of("Browse chapters"),
                onPrimary = { coverVisible = false },
                onClose = onBack,
            )
        }
        return
    }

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
        GuardianHeader(title = str(R.string.px_guide), onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 6.dp,
                bottom = Spacing.xl + bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "search") {
                CupertinoTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = str(R.string.px_what_do_you_need),
                    leadingIcon = OkIcons.Search,
                )
            }
            if (query.isBlank()) {
                // Every chapter in one grid, in the guide's own order.
                item(key = "chapters") {
                    ChapterTiles(
                        AppGuideContent.sections.flatMap { section -> section.chapterIds.mapNotNull(AppGuideContent::chapter) },
                        onOpen = onOpenChapter,
                        modifier = Modifier.dashReveal(),
                    )
                }
                if (onStartWalkthrough != null) {
                    item(key = "walkthrough") {
                        TextButton(onClick = onStartWalkthrough, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                GuideWords.of("Or show me on the real screens"),
                                color = AppTheme.colors.accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            } else {
                val results = searchGuide(query).map { it.first }
                item(key = "results") {
                    if (results.isEmpty()) {
                        Text(
                            GuideWords.of("No chapter matches."),
                            style = OkType.body,
                            color = AppTheme.colors.secondaryLabel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        ChapterTiles(results, onOpen = onOpenChapter)
                    }
                }
            }
        }
    }
}

/** Chapters as white tiles, two to a row, each row as tall as its taller tile. */
@Composable
private fun ChapterTiles(chapters: List<GuideChapter>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        chapters.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { chapter ->
                    GuideChapterTile(chapter, { onOpen(chapter.id) }, Modifier.weight(1f).fillMaxHeight())
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One chapter as a tile: its icon in its own colour, its title and how long it takes to read. */
@Composable
private fun GuideChapterTile(chapter: GuideChapter, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 118.dp)
            .padding(15.dp),
    ) {
        Icon(
            chapter.icon,
            contentDescription = null,
            tint = hueOf(chapter.icon).ink(AppTheme.colors.dark),
            modifier = Modifier.size(28.dp),
        )
        Text(
            chapter.title,
            style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 20.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            GuideWords.fill("{1} min", readingMinutes(chapter)),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
            color = AppTheme.colors.secondaryLabel,
        )
    }
}
