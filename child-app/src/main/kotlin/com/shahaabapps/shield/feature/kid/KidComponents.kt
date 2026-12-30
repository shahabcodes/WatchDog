package com.shahaabapps.shield.feature.kid

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.core.content.ContextCompat
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Brand
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.DeviceAdmin
import com.shahaabapps.shield.enforcement.EnforcementPermissions
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import com.shahaabapps.shield.ui.kidTap
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val NAVY: Color @Composable get() = kidColors.ink
private val SEGMENT: Color @Composable get() = kidColors.segment

private val SEG_FONT = 15.sp
private val SEG_MIN_FONT = 10.sp
private const val SEG_SHRINK = 0.92f

// The thumb slides to the chosen side, a little past and back, while the words change colour.
private val SegEasing = CubicBezierEasing(0.3f, 1.2f, 0.4f, 1f)
private const val SEG_SLIDE_MS = 260
private const val SEG_INK_MS = 200

/** Where the chosen [KidSeg] of a row is, so the row can slide its thumb there. */
private class SegThumb {
    var spot by mutableStateOf<Rect?>(null)
}

private val LocalSegThumb = compositionLocalOf<SegThumb?> { null }

/** The child's avatar colours: the same as in Watch Dog, seeded by the kid key. */
internal fun avatarBrush(child: ChildAccount) =
    Brush.linearGradient(Brand.avatarColors(child.kidKey))

/** What Shield needs that's still off on this phone, rechecked while shown. */
internal class SetupStatus(val missing: List<String>) {
    val complete get() = missing.isEmpty()
}

@Composable
internal fun rememberSetupStatus(): SetupStatus {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            tick++
        }
    }
    return remember(tick) {
        buildList {
            if (!EnforcementPermissions.isAccessibilityEnabled(context)) add("app blocking")
            if (!EnforcementPermissions.hasUsageAccess(context)) add("screen time")
            val loc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (!loc) add("location")
            // The parent turned uninstall protection on, but Shield isn't an admin yet.
            if (ProtectionLocalStore.isBlocked(context) &&
                !DeviceAdmin.isActive(context)
            ) add("uninstall protection")
        }.let(::SetupStatus)
    }
}

/** The grey track a row of [KidSeg] sits in. */
@Composable
internal fun KidSegRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val thumb = remember { SegThumb() }
    Box(modifier.fillMaxWidth().clip(SEG_TRACK).background(kidColors.track).padding(4.dp)) {
        thumb.spot?.let { SegThumbBox(it, Modifier.matchParentSize()) }
        CompositionLocalProvider(LocalSegThumb provides thumb) {
            Row(modifier = Modifier.fillMaxWidth().selectableGroup(), content = content)
        }
    }
}

/** The white thumb under the chosen segment. It slides when another is chosen; it jumps when the phone asks for less motion. */
@Composable
private fun SegThumbBox(spot: Rect, modifier: Modifier = Modifier) {
    val move: AnimationSpec<Float> = if (rememberReducedMotion()) snap() else tween(SEG_SLIDE_MS, easing = SegEasing)
    val left = animateFloatAsState(spot.left, move, label = "segLeft")
    val width = animateFloatAsState(spot.width, move, label = "segWidth")
    Box(
        modifier
            .layout { measurable, constraints ->
                val size = Constraints.fixed(width.value.roundToInt().coerceAtLeast(0), spot.height.roundToInt())
                val placeable = measurable.measure(size)
                // Placed from the left edge whatever the reading direction: that is how the segment was measured.
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(left.value.roundToInt(), spot.top.roundToInt()) }
            }
            .softShadow(3.dp, SEG_THUMB)
            .clip(SEG_THUMB)
            .background(SEGMENT),
    )
}

@Composable
internal fun KidSeg(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // At large font a label like "Supervised" no longer fits a third of the row:
    // shrink it until it does rather than cut its last letter.
    var size by remember(label) { mutableStateOf(SEG_FONT) }
    var fitted by remember(label) { mutableStateOf(false) }
    // In a row the row draws the thumb, so it can slide. Outside one, and until the row knows where
    // this segment is, the thumb is drawn here as before.
    val thumb = LocalSegThumb.current
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val spot = bounds
    if (thumb != null && selected && spot != null) SideEffect { thumb.spot = spot }
    val own = selected && thumb?.spot == null
    val ink by animateColorAsState(
        if (selected) NAVY else kidColors.muted,
        if (rememberReducedMotion()) snap() else tween(SEG_INK_MS),
        label = "segInk",
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .onGloballyPositioned { at ->
                val from = at.parentCoordinates?.localPositionOf(at, Offset.Zero) ?: Offset.Zero
                bounds = Rect(from, at.size.toSize())
            }
            .then(if (own) Modifier.softShadow(3.dp, SEG_THUMB) else Modifier)
            .clip(SEG_THUMB)
            .background(if (own) SEGMENT else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = ink,
            fontWeight = FontWeight.SemiBold,
            fontSize = size,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { layout ->
                if (layout.didOverflowWidth && size.value > SEG_MIN_FONT.value) {
                    size = (size.value * SEG_SHRINK).sp
                } else {
                    fitted = true
                }
            },
            modifier = Modifier.drawWithContent { if (fitted) drawContent() },
        )
    }
}

/** The pale blue at the top of a page, fading out a little way down. It stays put while the page scrolls. */
@Composable
internal fun Modifier.kidWash(): Modifier {
    val wash = AppTheme.colors.wash
    return drawBehind { drawRect(Brush.verticalGradient(listOf(wash, wash.copy(alpha = 0f)), endY = WASH_HEIGHT.toPx())) }
}

/** A page's own name at its top: "My time", "My apps", "Me". */
@Composable
internal fun KidPageTitle(text: String) {
    Box(Modifier.heightIn(min = 50.dp), contentAlignment = Alignment.CenterStart) {
        Text(text, color = kidColors.ink, style = OkType.pageTitle, modifier = Modifier.semantics { heading() })
    }
}

/** The name of a group of things, on the page or at the top of a card. */
@Composable
internal fun KidLabel(text: String, modifier: Modifier = Modifier, size: TextUnit = 19.sp, trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().heightIn(min = 42.dp)) {
        Text(
            text,
            color = kidColors.ink,
            fontSize = size,
            lineHeight = size * LABEL_LINE,
            fontWeight = OkWeight.Title,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

/** A white card holding a list or a group. */
@Composable
internal fun KidCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(Shapes.listCard).background(kidColors.card).padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** An icon in its hue on a pale rounded square of the same hue. */
@Composable
internal fun KidIconBox(icon: ImageVector, hue: KidHue, modifier: Modifier = Modifier, size: Dp = 44.dp, fill: Color = hue.bg) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(RoundedCornerShape(size * ICON_BOX_CORNER)).background(fill),
    ) {
        Icon(icon, contentDescription = null, tint = hue.ink, modifier = Modifier.size(size * ICON_IN_BOX))
    }
}

/** One line of a list card: an icon, a name, a second line, and an arrow when it opens something. */
@Composable
internal fun KidRow(
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    leading: (@Composable () -> Unit)? = null,
    divider: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        if (divider) HorizontalDivider(color = kidColors.line, modifier = Modifier.padding(start = 60.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .heightIn(min = 66.dp)
                .padding(vertical = 10.dp),
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, color = kidColors.ink, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
                if (sub != null) {
                    Text(sub, color = kidColors.muted, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (onClick != null) Icon(OkIcons.Next, contentDescription = null, tint = kidColors.muted, modifier = Modifier.size(18.dp))
        }
    }
}

/** A tile that opens a page: its icon on top, its name and one line about it at the bottom. */
@Composable
internal fun KidLeaf(icon: ImageVector, hue: KidHue, title: String, sub: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .heightIn(min = 116.dp)
            .kidTap(LEAF, onClick = onClick)
            .background(kidColors.card)
            .border(1.5.dp, kidColors.line, LEAF)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        KidIconBox(icon, hue, size = 42.dp)
        Column(Modifier.padding(top = 10.dp)) {
            Text(title, color = kidColors.ink, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = OkWeight.Title)
            if (sub != null) {
                Text(sub, color = kidColors.muted, fontSize = 15.sp, lineHeight = 19.5.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

/** Two leaves side by side, both as tall as the taller one. Each gets the modifier that shares the width. */
@Composable
internal fun KidLeafPair(content: @Composable RowScope.(Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        content(Modifier.weight(1f).fillMaxHeight())
    }
}

/** A quiet note under a list: an icon and a sentence on the soft fill. */
@Composable
internal fun KidNote(icon: ImageVector, hue: KidHue, text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.secondButton)
            .background(kidColors.soft)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = hue.ink, modifier = Modifier.size(26.dp))
        Text(text, color = kidColors.ink, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
    }
}

/** A small button at the end of a row: "Cancel", "Why", "Turn on". */
@Composable
internal fun KidMiniButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Color = kidColors.soft) {
    val press = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressBounce(press)
            .clip(Shapes.card)
            .background(fill)
            .clickable(press, LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
    ) {
        val ink = if (fill == Color.White) MINI_INK else kidColors.ink
        Text(text, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** One app as a tile: its icon, its name and what is left of it. [dim] greys a closed app; [eye] marks one with screenshots. */
@Composable
internal fun KidAppTile(
    label: String,
    iconBase64: String?,
    line: String,
    modifier: Modifier = Modifier,
    dim: Boolean = false,
    eye: Boolean = false,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    // A tile that opens something gives a little under the finger; one that only shows is still.
    val tap = if (onClick == null) Modifier.clip(Shapes.card) else Modifier.kidTap(Shapes.card, onClickLabel, onClick)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.then(tap)) {
        Box {
            KidAppIcon(iconBase64, label, size = 62.dp, dim = dim)
            if (eye) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                        .size(EYE_BADGE)
                        .clip(CircleShape)
                        .background(kidColors.card),
                ) {
                    Icon(OkIcons.Eye, contentDescription = null, tint = KidHues.Green.ink, modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(
            label,
            color = if (dim) kidColors.muted else kidColors.ink,
            fontSize = 14.5.sp,
            lineHeight = 17.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        Text(line, color = kidColors.muted, fontSize = 14.5.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tiles four to a row, the last row padded so every tile keeps its width. */
@Composable
internal fun <T> KidTileGrid(items: List<T>, perRow: Int = TILES_PER_ROW, tile: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { tile(it, Modifier.weight(1f)) }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private val SEG_TRACK = RoundedCornerShape(18.dp)
private val SEG_THUMB = RoundedCornerShape(14.dp)
private val LEAF = RoundedCornerShape(24.dp)
private val WASH_HEIGHT = 230.dp
private val MINI_INK = Color(0xFF14213D)
private const val LABEL_LINE = 1.25f
private const val ICON_BOX_CORNER = 0.34f
private const val ICON_IN_BOX = 0.55f
private const val TILES_PER_ROW = 4

/** Shown in place of a number that hasn't loaded yet (never "0", which reads as a real count). */
internal const val NOT_LOADED = "—"

/** A card saying its content is still loading, where an empty state would be a wrong answer. */
@Composable
internal fun KidLoadingCard(label: String) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(Shapes.listCard).background(kidColors.card),
        contentAlignment = Alignment.Center,
    ) {
        LoadingView(label = label)
    }
}

internal fun formatDur(min: Int): String = shortDuration(min)

/** A time in full, as My time writes it: "45 min", "2 h", "2 h 40 min". */
internal fun longDur(min: Int): String {
    val m = min.coerceAtLeast(0)
    val hours = m / MINUTES_PER_HOUR
    val rest = m % MINUTES_PER_HOUR
    return when {
        hours == 0 -> str(R.string.kv_dur_min, rest)
        rest == 0 -> str(R.string.kv_dur_h, hours)
        else -> str(R.string.kv_dur_h_min, hours, rest)
    }
}
