package com.shahaabapps.watchdog.feature.geofence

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.shahaabapps.core.ui.components.OkToastHost
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.watchdog.R

/**
 * A page of the Map with a back header (prototype "Places", "Edit a place", "The
 * day in stops"): the whole screen in the page colour, Back at the start, the
 * title in the middle, and the parts one under another, 16 dp apart, scrolling.
 * It covers the Menu, as the prototype's pages do; Back (the button or the
 * phone's) closes it.
 */
@Composable
internal fun MapPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        PageWindow()
        TourLayer()
        Box(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
            // The top of a page is washed in the sky colour, fading into the page.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(TOP_WASH)
                    .background(Brush.verticalGradient(listOf(AppTheme.colors.wash, Color.Transparent))),
            )
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                PageHeader(title, onBack)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = content,
                )
            }
            // The page is a window of its own, over the shell's notes: it shows them itself ("Place deleted", Undo).
            OkToastHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp))
        }
    }
}

private val TOP_WASH = 220.dp

/** The page's window: no dim behind it, and dark status-bar icons on a light page. */
@Composable
private fun PageWindow() {
    val view = LocalView.current
    val dark = AppTheme.colors.dark
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.setDimAmount(0f)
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
