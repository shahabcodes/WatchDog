package com.shahaabapps.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.tracked

// The redesign's shared controls. Nothing here is smaller than 48 dp to touch.

/** The soft blue-grey shadow under cards, tiles and round buttons. */
fun Modifier.softShadow(elevation: Dp, shape: Shape): Modifier =
    shadow(elevation, shape, ambientColor = SHADOW, spotColor = SHADOW)

/** Shrinks a little while pressed and springs back with a slight overshoot; still under reduced motion. */
@Composable
fun Modifier.pressBounce(interaction: MutableInteractionSource, enabled: Boolean = true): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val still = rememberReducedMotion()
    val scale by animateFloatAsState(
        if (pressed && enabled && !still) PRESSED_SCALE else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * The main button with an icon: 60 dp tall, blue, saying exactly what it will do
 * ("Ring Leo"). Without an icon use [CupertinoPrimaryButton], which looks the same.
 * With [big] false it is the design's plain button: 54 dp tall, 18 dp corners, 17 sp
 * words ("Save" in a sheet, "Continue" on a setup step).
 */
@Composable
fun OkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    big: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val fill = AppTheme.colors.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (big) 60.dp else 54.dp)
            .pressBounce(interaction, enabled)
            .clip(if (big) Shapes.mainButton else Shapes.secondButton)
            .background(if (enabled) fill else fill.copy(alpha = DISABLED))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = if (big) 15.dp else 13.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = AppTheme.colors.onPrimary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text,
            style = if (big) OkType.button else OkType.button.copy(fontSize = 17.sp),
            color = AppTheme.colors.onPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A quieter button beside or inside a card: "No", "How to fix", "Look". At least 48 dp tall,
 * 15 sp bold. Soft grey-blue unless [filled] (blue); on a tinted notice card pass the
 * card's white as [fill], as the design does there, with [ink] for its words where that
 * white stays white in the dark theme.
 */
@Composable
fun OkSmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    fill: Color = Color.Unspecified,
    ink: Color = Color.Unspecified,
) {
    val words = when {
        filled -> AppTheme.colors.onPrimary
        ink != Color.Unspecified -> ink
        else -> MaterialTheme.colorScheme.onSurface
    }
    val ground = when {
        filled -> AppTheme.colors.primary
        fill != Color.Unspecified -> fill
        else -> AppTheme.colors.soft
    }
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .pressBounce(interaction)
            .clip(shape)
            .background(ground)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
    ) {
        Text(
            text,
            style = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp),
            color = words,
            maxLines = 1,
        )
    }
}

/** A round white button holding one icon: settings, help, back. 48 dp. */
@Composable
fun OkRoundButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .pressBounce(interaction)
            .softShadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(AppTheme.colors.card)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
    }
}

/**
 * A tile to choose: a child, a length of time. The chosen one is light blue with
 * a blue edge; TalkBack hears it as selected.
 */
@Composable
fun OkChoiceTile(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val edge = if (selected) BorderStroke(2.dp, AppTheme.colors.primary) else BorderStroke(1.dp, AppTheme.colors.separator)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .pressBounce(interaction)
            .clip(Shapes.tile)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.card)
            .border(edge, Shapes.tile)
            .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        content = content,
    )
}

/** A tinted square holding an icon, with its name under it: a quick action on Home. */
@Composable
fun OkActionTile(
    label: String,
    icon: ImageVector,
    fill: Color,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .pressBounce(interaction)
            .clip(Shapes.tile)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(60.dp).clip(RoundedCornerShape(21.dp)).background(fill),
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(31.dp))
        }
        Text(
            label,
            style = OkType.small.copy(fontSize = 15.sp, fontWeight = OkWeight.Label).tracked(TILE_TRACKING),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 7.dp),
        )
    }
}

/**
 * A sheet rising from the bottom, with its title: one question and one button.
 * It opens at its full height and closes on a drag down, a tap outside or Back.
 * [footer] (the button of a sheet with many choices) stays in sight while the rest scrolls.
 */
@Composable
fun OkSheet(
    title: String,
    onDismiss: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    OkSheetFrame(onDismiss, footer = footer) {
        OkSheetTitle(title, Modifier.padding(bottom = 16.dp))
        content()
    }
}

/** The same sheet with no title of its own: what it holds starts with a picture. */
@Composable
fun OkBareSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    OkSheetFrame(onDismiss, content = content)
}

/** A sheet comes up leaning out of the page and straightens as it lands. Flat under reduced motion. */
@Composable
fun Modifier.sheetRise(): Modifier {
    if (rememberReducedMotion()) return this
    val lean = remember { Animatable(SHEET_LEAN) }
    LaunchedEffect(lean) { lean.animateTo(0f, tween(SHEET_RISE_MS, easing = SHEET_RISE)) }
    return graphicsLayer {
        if (lean.value != 0f) {
            transformOrigin = TransformOrigin(SHEET_MIDDLE, 1f)
            cameraDistance = SHEET_CAMERA
            rotationX = lean.value
        }
    }
}

/** A sheet's title: 25 sp, at the start edge, 30 dp under the sheet's top. */
@Composable
internal fun OkSheetTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = OkType.sheetTitle.tracked(SHEET_TITLE_TRACKING),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth().semantics { heading() },
    )
}

/**
 * The design's sheet without a title: 30 dp top corners, the grey handle 10 dp from
 * the top, 20 dp at the sides, 30 dp above the first line and under the last.
 * [dismissible] false keeps it open against a drag, a tap outside and Back.
 * [footer] stands under [content] and does not scroll with it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OkSheetFrame(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissible: Boolean = true,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pull = remember { SheetPull() }
    val closing by rememberUpdatedState(onDismiss)
    // One lambda for the life of the sheet: its state is remembered by it.
    val letGo = remember(pull) {
        { to: SheetValue ->
            // Let go far enough down, or tapped outside: the sheet and the dim are gone at once.
            val closes = to == SheetValue.Hidden && pull.lets()
            if (closes) pull.close(closing)
            to != SheetValue.Hidden || closes
        }
    }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = if (dismissible) letGo else STAY_OPEN)
    val scroll = rememberScrollState()
    pull.offset = { runCatching { state.requireOffset() }.getOrNull() }
    pull.scrolled = { scroll.value }
    with(LocalDensity.current) {
        pull.far = SHEET_PULL.toPx()
        pull.fast = SHEET_FLICK.toPx()
    }
    ModalBottomSheet(
        onDismissRequest = { pull.close(onDismiss) },
        modifier = Modifier.sheetRise().watchPull(pull),
        sheetState = state,
        shape = Shapes.sheet,
        containerColor = AppTheme.colors.card,
        scrimColor = SHEET_SCRIM,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissible),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 15.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.strongLine),
            )
        },
    ) {
        // A sheet taller than the screen (many children, several devices) scrolls instead of losing its button.
        Column(
            modifier
                .fillMaxWidth()
                .then(if (footer == null) Modifier.verticalScroll(scroll) else Modifier)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
        ) {
            if (footer == null) {
                content()
            } else {
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll), content = content)
                footer()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private val STAY_OPEN: (SheetValue) -> Boolean = { it != SheetValue.Hidden }

private const val SHEET_TITLE_TRACKING = -0.03f
private const val TILE_TRACKING = -0.018f

private val SHADOW = Color(0xFF5B7BB5)
private const val PRESSED_SCALE = 0.96f
private const val DISABLED = 0.4f

/** How a sheet rises: how far it leans at first, about its bottom edge, and how long it takes to straighten. */
private const val SHEET_LEAN = -38f
private const val SHEET_RISE_MS = 340
private const val SHEET_MIDDLE = 0.5f
private const val SHEET_CAMERA = 6f
private val SHEET_RISE = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)

/** Behind an open sheet: the page dims to navy, not grey. */
private val SHEET_SCRIM = Color(0x8014213D)
