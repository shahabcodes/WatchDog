package com.shahaabapps.watchdog.feature.guide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.Celebrations
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.dashReveal
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseColors
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.feature.guide.illustrations.GuideIllustration
import kotlinx.coroutines.launch
import java.util.Locale

// ---- Chapters ---------------------------------------------------------------------

/**
 * The chapters as a swipeable pager, opened at [startChapterId]. Each page is a
 * navy header (illustration, eyebrow, title, tagline) over a sheet with where to
 * find it, the numbered steps and a tip. Finishing the last chapter celebrates and
 * shows the closing page. [onBack] returns to the index; [onExit] leaves the guide.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppGuideChapterScreen(
    startChapterId: String,
    childName: String?,
    onBack: () -> Unit,
    onExit: () -> Unit,
    /** Runs a chapter's live guide over the real screen (a [FeatureGuides] id). */
    onShowMe: ((String) -> Unit)? = null,
) {
    val chapters = AppGuideContent.chapters
    val context = LocalContext.current
    val prefs = remember { AppGuidePrefs(context) }
    DisposableEffect(Unit) { onDispose { prefs.markSeen() } }
    val reduced = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = AppGuideContent.indexOf(startChapterId).coerceAtLeast(0)) {
        chapters.size
    }
    var finished by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    NavyStatusBar()

    // A chapter counts as read once its page has settled on screen.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { prefs.markOpened(chapters[it].id) }
    }

    fun goTo(page: Int) {
        scope.launch {
            if (reduced) pagerState.scrollToPage(page) else pagerState.animateScrollToPage(page)
        }
    }

    if (finished) {
        BackHandler { finished = false }
        LighthouseType {
            GuideHeroPage(
                eyebrow = GuideWords.of("YOU'RE ALL SET"),
                headline = GuideWords.of("You know Okiddo inside out."),
                subtitle = GuideWords.of("Open this guide again any time from Settings → App guide."),
                primaryText = GuideWords.of("Done"),
                onPrimary = onExit,
                secondaryText = GuideWords.of("Browse chapters"),
                onSecondary = onBack,
                onClose = onExit,
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LighthouseColors.NavyDeep),
    ) {
        // Fixed top bar: back to the index, position, all chapters, close.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
        ) {
            NavyCircleButton(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = GuideWords.of("Back to the guide's chapters"),
                onClick = onBack,
            )
            Text(
                GuideWords.fill("{1} of {2}", pagerState.currentPage + 1, chapters.size),
                color = LighthouseColors.Subtitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(start = 14.dp),
            )
            // This chapter on the real screen, when it has a live guide.
            val liveGuide = FeatureGuides.forChapter(chapters[pagerState.currentPage].id)
            if (onShowMe != null && liveGuide != null) {
                Text(
                    GuideWords.of("Show me"),
                    color = LighthouseColors.NavyDeep,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable(role = Role.Button) { onShowMe(liveGuide) }
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .semantics { contentDescription = GuideWords.of("Show me this on the screen") },
                )
            }
            NavyCircleButton(
                Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = GuideWords.of("Jump to a chapter"),
                onClick = { showAll = true },
            )
            Spacer(Modifier.width(10.dp))
            NavyCircleButton(Icons.Filled.Close, contentDescription = GuideWords.of("Close the guide"), onClick = onExit)
        }
        HorizontalPager(
            state = pagerState,
            key = { chapters[it].id },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val isLast = page == chapters.lastIndex
            ChapterPage(
                chapter = chapters[page],
                number = page + 1,
                childName = childName,
                nextTitle = chapters.getOrNull(page + 1)?.title,
                onNext = {
                    if (isLast) {
                        prefs.markSeen()
                        Celebrations.saved()
                        finished = true
                    } else {
                        goTo(page + 1)
                    }
                },
                onPrevious = if (page > 0) ({ goTo(page - 1) }) else null,
                onAllChapters = { showAll = true },
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.card)
                .navigationBarsPadding()
                .padding(vertical = 12.dp),
        ) {
            PageDots(count = chapters.size, current = pagerState.currentPage, reduced = reduced)
        }
    }

    if (showAll) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showAll = false }, sheetState = sheetState) {
            AllChaptersSheet(
                current = pagerState.currentPage,
                opened = remember(pagerState.settledPage) { prefs.openedChapters() },
                onPick = { index -> showAll = false; goTo(index) },
            )
        }
    }
}

/** One chapter: navy header with its illustration, then the sheet of steps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChapterPage(
    chapter: GuideChapter,
    number: Int,
    childName: String?,
    nextTitle: String?,
    onNext: () -> Unit,
    onPrevious: (() -> Unit)?,
    onAllChapters: () -> Unit,
) {
    val sheetColor = AppTheme.colors.card
    val section = AppGuideContent.sectionOf(chapter.id)?.label.orEmpty()
    Box(Modifier.fillMaxSize()) {
        // Sheet colour under the lower half, so a short chapter never shows navy below its sheet.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .background(sheetColor),
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.background(LighthouseColors.NavyDeep)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    GuideIllustration(
                        chapterId = chapter.id,
                        contentDescription = chapter.title,
                        childName = childName,
                    )
                    // Arabic letters join: spacing them apart, or squeezing them, breaks the words.
                    val arabic = AppText.locale().language == AppText.ARABIC
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            GuideWords.fill("CHAPTER {1} · {2}", "%02d".format(Locale.US, number), section.uppercase()),
                            color = LighthouseColors.Subtitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (arabic) 0.sp else 2.sp,
                        )
                        Text(
                            chapter.title,
                            color = Color.White,
                            fontFamily = AppFonts.lighthouse,
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = if (arabic) 0.sp else (-0.7).sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            AppGuideContent.personalise(chapter.tagline, childName),
                            color = LighthouseColors.Subtitle,
                            fontSize = 15.sp,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(sheetColor)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    GuideSectionLabel(GuideWords.of("Where to find it"))
                    WhereToFind(chapter.whereToFind)
                    GuideSectionLabel(GuideWords.of("Step by step"), Modifier.padding(top = Spacing.xs))
                    chapter.steps.forEachIndexed { i, step ->
                        StepCard(
                            number = i + 1,
                            step = step,
                            childName = childName,
                            modifier = Modifier.dashReveal(delayMillis = i * 40),
                        )
                    }
                    chapter.tip?.let { tip ->
                        TipCard(
                            text = AppGuideContent.personalise(tip, childName),
                            modifier = Modifier.dashReveal(delayMillis = chapter.steps.size * 40),
                        )
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    CupertinoPrimaryButton(
                        text = if (nextTitle == null) GuideWords.of("Got it") else GuideWords.fill("Next: {1}", nextTitle),
                        onClick = onNext,
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (onPrevious != null) {
                            CupertinoTextButton(text = GuideWords.of("Previous"), onClick = onPrevious, modifier = Modifier.weight(1f))
                        }
                        CupertinoTextButton(text = GuideWords.of("All chapters"), onClick = onAllChapters, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
