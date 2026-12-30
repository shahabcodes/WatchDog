package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.LetterEasing
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/** One place the menu leads to. [color] tints its icon; null is the quiet grey of Settings. */
internal class MenuEntry(
    val label: String,
    val detail: String,
    val icon: ImageVector,
    val color: ChildColor?,
    /** The page now on screen. */
    val current: Boolean = false,
    val badge: Int = 0,
    val open: () -> Unit,
)

/**
 * The one way to get around: a pill at the bottom of every main page. It opens
 * the menu and, while that is open, closes it. [waiting] is how many asks wait
 * for an answer. The page fades into its own colour ([page]) behind the pill,
 * so words scrolling under it do not show right behind it.
 */
@Composable
internal fun MenuPill(open: Boolean, waiting: Int, onToggle: () -> Unit, modifier: Modifier = Modifier, page: Color = Color.Unspecified) {
    val interaction = remember { MutableInteractionSource() }
    // Dark on a light page, light on a dark one, so it stands off both.
    val fill = MaterialTheme.colorScheme.onBackground
    val ink = MaterialTheme.colorScheme.background
    val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fade = Modifier.drawBehind {
        // Under the open menu the page is dimmed instead.
        if (open || page == Color.Unspecified) return@drawBehind
        val top = size.height - FADE_HEIGHT.toPx()
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, FADE_FULL_AT to page, startY = top, endY = size.height),
            topLeft = Offset(0f, top),
            size = Size(size.width, FADE_HEIGHT.toPx()),
        )
    }
    Box(
        // 24 dp from the bottom of the screen, and never closer than 10 dp to the phone's own navigation bar.
        modifier.fillMaxWidth().then(fade).padding(bottom = maxOf(PILL_FROM_BOTTOM, bars + 10.dp), top = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .tourTarget("nav.bar")
                    .pressBounce(interaction)
                    .softShadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(fill)
                    .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onToggle)
                    .semantics {
                        stateDescription = if (open) str(R.string.p_open) else str(R.string.p_closed)
                        if (waiting > 0 && !open) contentDescription = str(R.string.p_menu_x_waiting_for_an_answer, waiting)
                    }
                    .heightIn(min = 56.dp)
                    .padding(start = 21.dp, end = 26.dp),
            ) {
                Icon(if (open) OkIcons.Close else OkIcons.Menu, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(if (open) str(R.string.p_close) else str(R.string.p_menu), style = OkType.button.copy(fontSize = 17.sp), color = ink)
            }
            if (waiting > 0 && !open) CountBadge(waiting, onPill = true, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-9).dp))
        }
    }
}

@Composable
private fun CountBadge(count: Int, onPill: Boolean, modifier: Modifier = Modifier) {
    // On the pill the count has a ring in the page's colour; on a menu tile it sits flat.
    val side = if (onPill) 25.dp else 24.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(AppTheme.colors.card.copy(alpha = if (onPill) 1f else 0f))
            .padding(if (onPill) 3.dp else 0.dp)
            .defaultMinSize(minWidth = side, minHeight = side)
            .clip(CircleShape)
            .background(BADGE)
            .padding(horizontal = 6.dp),
    ) {
        val text = if (count > MAX_COUNT) "$MAX_COUNT+" else "$count"
        Text(text, fontSize = if (onPill) 15.sp else 13.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

/**
 * The open menu: a card over a dimmed page, just above the pill. With several
 * children, the faces at the top choose whose Apps, Inbox and Map open.
 */
@Composable
internal fun BoxScope.MenuCard(
    open: Boolean,
    entries: List<MenuEntry>,
    onClose: () -> Unit,
    onFind: () -> Unit,
) {
    val still = rememberReducedMotion()
    val rise = with(LocalDensity.current) { RISE.roundToPx() }
    AnimatedVisibility(open, enter = fadeIn(tween(SCRIM_MS)), exit = fadeOut(tween(SCRIM_MS))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(SCRIM)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = str(R.string.p_close_the_menu),
                    onClick = onClose,
                ),
        )
    }
    val origin = TransformOrigin(0.5f, 1f)
    AnimatedVisibility(
        open,
        // It comes up out of the pill: a little smaller and lower, landing just past its place. Closing runs it back.
        enter = fadeIn(tween(FADE_MS)) +
            if (still) fadeIn() else scaleIn(grow(), initialScale = SMALL, transformOrigin = origin) + slideInVertically(grow()) { rise },
        exit = fadeOut(tween(FADE_MS)) +
            if (still) fadeOut() else scaleOut(grow(), targetScale = SMALL, transformOrigin = origin) + slideOutVertically(grow()) { rise },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 16.dp)
            // Before the pill is measured the inset is 0: never a negative padding.
            .padding(bottom = (LocalBottomBarInset.current - MENU_CLEAR + 8.dp).coerceAtLeast(0.dp)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .softShadow(16.dp, RoundedCornerShape(32.dp))
                .clip(RoundedCornerShape(32.dp))
                .background(AppTheme.colors.card)
                // Nothing behind the card is tapped through it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
        ) {
            // Settings is not a place in the family's day: a small button on the card's top row.
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                FindButton(onFind, Modifier.weight(1f))
                entries.firstOrNull { it.color == null }?.let { SettingsButton(it) }
            }
            entries.filter { it.color != null }.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { MenuTile(it, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

/** Looks like a search field; opens "Find anything". */
@Composable
private fun FindButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp),
    ) {
        Icon(OkIcons.Search, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
        Text(
            str(R.string.find_anything),
            style = OkType.label,
            color = AppTheme.colors.secondaryLabel,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun SettingsButton(entry: MenuEntry, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button, onClick = entry.open)
            .padding(start = 13.dp, end = 16.dp),
    ) {
        Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        Text(
            entry.label,
            style = OkType.label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** A menu tile swells a little under the finger. */
@Composable
private fun Modifier.pressGrow(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val still = rememberReducedMotion()
    val scale by animateFloatAsState(if (pressed && !still) TILE_PRESSED else 1f, tween(TILE_PRESS_MS), label = "tile")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
private fun MenuTile(entry: MenuEntry, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    val fill = if (dark) AppTheme.colors.soft else entry.color?.let(::tileFill) ?: AppTheme.colors.soft
    val ink = entry.color?.ink(dark) ?: MaterialTheme.colorScheme.onSurface
    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .heightIn(min = 78.dp)
                .pressGrow(interaction)
                .clip(shape)
                .background(fill)
                .then(if (entry.current) Modifier.border(BorderStroke(2.5.dp, AppTheme.colors.primary), shape) else Modifier)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = entry.open)
                .semantics { if (entry.current) stateDescription = str(R.string.p_you_are_here) }
                .padding(horizontal = 13.dp, vertical = 8.dp),
        ) {
            Icon(entry.icon, contentDescription = null, tint = ink, modifier = Modifier.size(31.dp))
            Column(Modifier.padding(start = 11.dp)) {
                Text(
                    entry.label,
                    style = OkType.label.copy(fontSize = 17.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    entry.detail,
                    style = OkType.body.copy(fontSize = 14.5.sp, lineHeight = 17.5.sp),
                    color = if (dark) AppTheme.colors.secondaryLabel else TILE_SECOND,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        if (entry.badge > 0) CountBadge(entry.badge, onPill = false, Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 11.dp))
    }
}

/** The soft ground of a menu tile, by the colour of its icon. */
private fun tileFill(color: ChildColor): Color = when (color) {
    ChildColor.BLUE -> TILE_BLUE
    ChildColor.CORAL -> TILE_CORAL
    ChildColor.VIOLET -> TILE_VIOLET
    ChildColor.GREEN -> TILE_GREEN
    ChildColor.YELLOW -> TILE_YELLOW
    ChildColor.PINK -> color.from(false)
}

private val SCRIM = Color(0x6B0E1730)
private val TILE_BLUE = Color(0xFFE3EEFF)
private val TILE_CORAL = Color(0xFFFFE9E3)
private val TILE_VIOLET = Color(0xFFECE8FF)
private val TILE_GREEN = Color(0xFFDBF6EC)
private val TILE_YELLOW = Color(0xFFFFF0CC)
private val BADGE = Color(0xFFE8513B)
private val TILE_SECOND = Color(0xFF46526B)
private val FADE_HEIGHT = 112.dp
private val PILL_FROM_BOTTOM = 24.dp
private const val FADE_FULL_AT = 0.62f
private const val MAX_COUNT = 9
private const val FADE_MS = 160

/** The dimming of the page behind the menu. */
private const val SCRIM_MS = 220
private const val GROW_MS = 280
private const val SMALL = 0.95f

/** The menu starts this far below its place. */
private val RISE = 18.dp

/** A pressed tile's size, and how long it takes to get there. */
private const val TILE_PRESSED = 1.06f
private const val TILE_PRESS_MS = 140

private fun <T> grow() = tween<T>(GROW_MS, easing = LetterEasing)
