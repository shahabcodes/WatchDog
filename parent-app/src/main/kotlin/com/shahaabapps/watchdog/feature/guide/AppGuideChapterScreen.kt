package com.shahaabapps.watchdog.feature.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.ui.shell.PinnedPage
import com.shahaabapps.watchdog.ui.shell.hueOf

/**
 * One chapter of the guide on a plain page: its mark, where to find it, the numbered steps and what is good to
 * know. "Show me how" at the foot runs the same steps over the real screen, where the chapter has that
 * ([onShowMe]); else "Got it" goes back. [onBack] returns to the index; [onExit] leaves the guide.
 */
@Composable
fun AppGuideChapterScreen(
    startChapterId: String,
    childName: String?,
    onBack: () -> Unit,
    onExit: () -> Unit,
    /** Runs a chapter's live guide over the real screen (a [FeatureGuides] id). */
    onShowMe: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val prefs = remember { AppGuidePrefs(context) }
    DisposableEffect(Unit) { onDispose { prefs.markSeen() } }
    val chapter = AppGuideContent.chapter(startChapterId)
    if (chapter == null) {
        // A link to a chapter there no longer is: nothing to read here.
        LaunchedEffect(Unit) { onExit() }
        return
    }
    val live = FeatureGuides.forChapter(chapter.id)
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = chapter.title, onBack = onBack)
        PinnedPage(
            bottom = {
                if (onShowMe != null && live != null) {
                    CupertinoPrimaryButton(GuideWords.of("Show me how"), onClick = { onShowMe(live) })
                } else {
                    CupertinoPrimaryButton(GuideWords.of("Got it"), onClick = onBack)
                }
            },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ChapterMark(chapter)
                WhereToFind(chapter.whereToFind)
            }
            chapter.steps.forEachIndexed { i, step -> GuideStepRow(i + 1, step, childName) }
            chapter.tip?.let { GuideTip(AppGuideContent.personalise(it, childName)) }
        }
    }
}

/** The chapter's icon, large, on its tinted square. */
@Composable
private fun ChapterMark(chapter: GuideChapter) {
    val dark = AppTheme.colors.dark
    val hue = hueOf(chapter.icon)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(28.dp)).background(hue.fill(dark)),
    ) {
        Icon(chapter.icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(42.dp))
    }
}

/** The way to the screen the chapter is about, on one small line. */
@Composable
private fun WhereToFind(path: String) {
    val parts = whereToFindParts(path)
    val spoken = GuideWords.fill("Where to find it: {1}", parts.joinToString(GuideWords.of(", then ")))
    // The arrow points the way the language is read.
    val arrow = if (LocalLayoutDirection.current == LayoutDirection.Rtl) " \u2190 " else GuideWords.PATH_ARROW
    Text(
        parts.joinToString(arrow),
        style = OkType.small,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
    )
}
