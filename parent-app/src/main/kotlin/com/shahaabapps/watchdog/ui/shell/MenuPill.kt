package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.kids.KidView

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
 * for an answer.
 */
@Composable
internal fun MenuPill(open: Boolean, waiting: Int, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    // Dark on a light page, light on a dark one, so it stands off both.
    val fill = MaterialTheme.colorScheme.onBackground
    val ink = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp, top = 6.dp), contentAlignment = Alignment.Center) {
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
                        stateDescription = if (open) "Open" else "Closed"
                        if (waiting > 0 && !open) contentDescription = "Menu, $waiting waiting for an answer"
                    }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 24.dp),
            ) {
                Icon(if (open) OkIcons.Close else OkIcons.Menu, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(if (open) "Close" else "Menu", style = OkType.button.copy(fontSize = 17.sp), color = ink)
            }
            if (waiting > 0 && !open) CountBadge(waiting, Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-6).dp))
        }
    }
}

@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .clip(CircleShape)
            .background(BADGE)
            .border(2.dp, AppTheme.colors.groupedBackground, CircleShape)
            .padding(horizontal = 5.dp),
    ) {
        val text = if (count > MAX_COUNT) "$MAX_COUNT+" else "$count"
        Text(text, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = OkWeight.Title, color = Color.White)
    }
}

/**
 * The open menu: a card over a dimmed page, just above the pill. With several
 * children, the faces at the top choose whose Apps, Inbox and Map open.
 */
@Composable
internal fun BoxScope.MenuCard(
    open: Boolean,
    kids: List<KidView>,
    pickedKid: KidView,
    onPickKid: (KidView) -> Unit,
    entries: List<MenuEntry>,
    onClose: () -> Unit,
) {
    val still = rememberReducedMotion()
    AnimatedVisibility(open, enter = fadeIn(tween(FADE_MS)), exit = fadeOut(tween(FADE_MS))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(SCRIM)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Close the menu",
                    onClick = onClose,
                ),
        )
    }
    val origin = TransformOrigin(0.5f, 1f)
    AnimatedVisibility(
        open,
        enter = fadeIn(tween(FADE_MS)) + if (still) fadeIn() else scaleIn(tween(GROW_MS), initialScale = SMALL, transformOrigin = origin),
        exit = fadeOut(tween(FADE_MS)) + if (still) fadeOut() else scaleOut(tween(FADE_MS), targetScale = SMALL, transformOrigin = origin),
        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp).padding(bottom = LocalBottomBarInset.current + 4.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .softShadow(16.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(AppTheme.colors.card)
                // Nothing behind the card is tapped through it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            if (kids.size > 1) KidPicker(kids, pickedKid, onPickKid)
            entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { MenuTile(it, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

/** Whose Apps, Inbox and Map the menu opens. */
@Composable
private fun KidPicker(kids: List<KidView>, picked: KidView, onPick: (KidView) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Apps, Inbox and Map for",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 6.dp, top = 2.dp),
        )
        kids.chunked(KIDS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kid ->
                    val selected = kid.key == picked.key
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.soft)
                            .then(if (selected) Modifier.border(BorderStroke(2.dp, AppTheme.colors.primary), shape) else Modifier)
                            .selectable(selected = selected, role = Role.RadioButton) { onPick(kid) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        ChildFace(kid.name, kid.key, size = 32.dp)
                        Text(
                            kid.name,
                            style = OkType.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTile(entry: MenuEntry, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    val fill = entry.color?.from(dark) ?: AppTheme.colors.soft
    val ink = entry.color?.ink(dark) ?: MaterialTheme.colorScheme.onSurface
    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .heightIn(min = 78.dp)
                .pressBounce(interaction)
                .clip(shape)
                .background(fill)
                .then(if (entry.current) Modifier.border(BorderStroke(2.5.dp, AppTheme.colors.primary), shape) else Modifier)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = entry.open)
                .semantics { if (entry.current) stateDescription = "You are here" }
                .padding(horizontal = 13.dp, vertical = 10.dp),
        ) {
            Icon(entry.icon, contentDescription = null, tint = ink, modifier = Modifier.size(31.dp))
            Column(Modifier.padding(start = 11.dp)) {
                Text(
                    entry.label,
                    style = OkType.label.copy(fontSize = 17.sp, lineHeight = 20.sp, fontWeight = OkWeight.Title),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    entry.detail,
                    style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 17.sp),
                    color = if (dark) AppTheme.colors.secondaryLabel else TILE_SECOND,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        if (entry.badge > 0) CountBadge(entry.badge, Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 10.dp))
    }
}

private val SCRIM = Color(0x8014213D)
private val BADGE = Color(0xFFE8513B)
private val TILE_SECOND = Color(0xFF46526B)
private const val MAX_COUNT = 9
private const val KIDS_PER_ROW = 2
private const val FADE_MS = 160
private const val GROW_MS = 240
private const val SMALL = 0.9f
