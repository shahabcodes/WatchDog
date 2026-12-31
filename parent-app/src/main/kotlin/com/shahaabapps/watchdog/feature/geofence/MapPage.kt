package com.shahaabapps.watchdog.feature.geofence

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.shahaabapps.core.ui.components.OkToastHost
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.watchdog.R
import kotlin.math.roundToInt

/**
 * A page of the Map with a back header (prototype "Places", "Edit a place", "The
 * day in stops"): the whole screen in the page colour, Back at the start, the
 * title in the middle, and the parts one under another, 16 dp apart, scrolling.
 * It covers the Menu, as the prototype's pages do; Back (the button or the
 * phone's) closes it. It slides in over what it was opened from, and out again
 * when it is left: anything on it that closes it goes through [LocalLeavePage].
 */
@Composable
internal fun MapPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val slide = remember { Animatable(1f) }
    val still = rememberReducedMotion()
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    var closing by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Once the page is on its way out, a second tap on it does nothing.
    val leave: (now: () -> Unit, after: () -> Unit) -> Unit = { now, after ->
        if (closing == null) {
            closing = after
            now()
        }
    }
    LaunchedEffect(closing == null) {
        val after = closing
        val to = if (after == null) 0f else 1f
        if (still) slide.snapTo(to) else slide.animateTo(to, tween(SLIDE_MS, easing = SLIDE_EASING))
        if (after != null) {
            after()
            // Still here: the page was not closed after all, and comes back.
            closing = null
        }
    }
    Dialog(
        onDismissRequest = { leave({}, onBack) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        PageWindow()
        TourLayer()
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Placed, not only drawn, aside: the walk-through measures where things on the page are.
                    .layout { page, constraints ->
                        val placed = page.measure(constraints)
                        val aside = (placed.width * slide.value).roundToInt()
                        layout(placed.width, placed.height) { placed.place(if (mirrored) -aside else aside, 0) }
                    }
                    .background(AppTheme.colors.groupedBackground),
            ) {
                // The top of a page is washed in the sky colour, fading into the page.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TOP_WASH)
                        .background(Brush.verticalGradient(listOf(AppTheme.colors.wash, Color.Transparent))),
                )
                Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                    PageHeader(title, onBack = { leave({}, onBack) })
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CompositionLocalProvider(LocalLeavePage provides leave) { content() }
                    }
                }
            }
            // The page is a window of its own, over the shell's notes: it shows them itself ("Place deleted", Undo).
            OkToastHost(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 58.dp),
                start = 14.dp,
                end = 14.dp,
                minHeight = 62.dp,
            )
        }
    }
}

/**
 * Leaves the page this is read on: `now` is done at once (what is saved or deleted never waits for
 * the page), and `after`, which closes it, when it has slid away.
 */
internal val LocalLeavePage = staticCompositionLocalOf<(now: () -> Unit, after: () -> Unit) -> Unit> {
    { now, after ->
        now()
        after()
    }
}

/** The design's move from one page to another. */
private const val SLIDE_MS = 340
private val SLIDE_EASING = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)

private val TOP_WASH = 220.dp

/**
 * The page's window: the whole screen, the clock's strip included (a dialog is otherwise kept out of it), no
 * dim behind it, and dark status-bar icons on a light page.
 */
@Composable
private fun PageWindow() {
    val view = LocalView.current
    val dark = AppTheme.colors.dark
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.setGravity(Gravity.TOP)
        window.setDimAmount(0f)
        // The page moves by itself; the phone's own fade for new windows is left out.
        window.setWindowAnimations(0)
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
    }
}

/** Back, the title in the middle, and the same room at the end so the title stays centred. */
@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(46.dp).clip(BACK_SHAPE).clickable(role = Role.Button, onClick = onBack),
        ) {
            Icon(
                OkIcons.Back,
                contentDescription = str(R.string.p_back),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            title,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
        )
        Spacer(Modifier.size(46.dp))
    }
}

private val BACK_SHAPE = RoundedCornerShape(17.dp)

/** The name of a part of a page: "Latest arrivals", "Size", "Icon" (prototype `.lab h3`, 20 sp). */
@Composable
internal fun PageLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 25.sp),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() },
    )
}
