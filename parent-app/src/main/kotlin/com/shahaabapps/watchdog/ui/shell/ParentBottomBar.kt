package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget

/** Which tabs show their label: all of them, only the selected one (bigger text), or none. */
private enum class LabelMode { All, Selected, None }

private val ICON_SIZE = 20.dp
private val BAR_HEIGHT = 68.dp
private val TAB_HEIGHT = 48.dp
private val TAB_MIN_WIDTH = 56.dp

/** Gap between the selected pill and the bar's edge, the same on all sides. */
private val BAR_INSET = (BAR_HEIGHT - TAB_HEIGHT) / 2
private val ICON_GAP = 6.dp
private val PAD_WIDE = 18.dp
private val PAD_NARROW = 12.dp
private val LABEL_STYLE = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)

// With only the selected label showing, it gets this many shares of the width to the others' one.
private const val SELECTED_WEIGHT = 2f

@Composable
internal fun ParentBottomBar(currentTab: String, onSelect: (Tab) -> Unit) {
    // Floating navy pill with a gold chip on the active tab (sign-in palette).
    // Dark mode: navy on near-black disappeared, so the bar is a raised grey with a fine edge.
    val dark = AppTheme.colors.dark
    val barColor = if (dark) Color(0xFF1B202B) else Color(0xFF00133F)
    Surface(
        shape = RoundedCornerShape(34.dp),
        color = barColor,
        border = if (dark) BorderStroke(1.dp, Color(0xFF2A3040)) else null,
        shadowElevation = 12.dp,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
            .fillMaxWidth()
            .tourTarget("nav.bar"),
    ) {
        // The pill sits the same distance from every edge of the bar: centred top to
        // bottom (the row fills the bar's height; it used to sit at the top, the pill
        // touching the edge), and the end tabs as far from the ends as from the top.
        BoxWithConstraints(Modifier.fillMaxWidth().height(BAR_HEIGHT).padding(horizontal = BAR_INSET)) {
            val mode = labelMode(maxWidth)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxSize(),
            ) {
                Tab.entries.forEach { tab ->
                    BarTab(tab, currentTab == tab.route, mode, onSelect)
                }
            }
        }
    }
}

// Large text or display size: the labels stop fitting side by side, so first only
// the selected tab keeps its label, then (very large) the bar shows icons alone.
@Composable
private fun labelMode(width: Dp): LabelMode {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(width, density) {
        val widest = with(density) {
            Tab.entries.maxOf { measurer.measure(it.label, LABEL_STYLE, maxLines = 1).size.width.toDp() }
        }
        val chrome = ICON_SIZE + ICON_GAP
        val slots = Tab.entries.size
        when {
            widest + chrome + PAD_WIDE * 2 <= width / slots -> LabelMode.All
            widest + chrome + PAD_NARROW * 2 <= width * SELECTED_WEIGHT / (slots - 1 + SELECTED_WEIGHT) -> LabelMode.Selected
            else -> LabelMode.None
        }
    }
}

@Composable
private fun BarTab(tab: Tab, selected: Boolean, mode: LabelMode, onSelect: (Tab) -> Unit) {
    val showLabel = mode == LabelMode.All || (mode == LabelMode.Selected && selected)
    val pad = if (selected && mode == LabelMode.All) PAD_WIDE else PAD_NARROW
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(TAB_HEIGHT)
            .widthIn(min = TAB_MIN_WIDTH)
            .clip(RoundedCornerShape(TAB_HEIGHT / 2))
            .background(if (selected) Color(0xFFF5B83D) else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab) { onSelect(tab) }
            .padding(horizontal = pad),
    ) {
        // Icons with the labels, as in Shield's bar: quicker to recognise.
        val ink = if (selected) Color(0xFF00133F) else Color(0xFFC7D3F0)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Without its label, the icon names the tab for TalkBack.
            Icon(
                tab.icon,
                contentDescription = if (showLabel) null else tab.label,
                tint = ink,
                modifier = Modifier.size(ICON_SIZE),
            )
            if (showLabel) {
                Spacer(Modifier.width(ICON_GAP))
                Text(
                    tab.label,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
