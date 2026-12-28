package com.shahaabapps.core.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
 */
@Composable
fun OkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val fill = AppTheme.colors.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .pressBounce(interaction, enabled)
            .clip(Shapes.mainButton)
            .background(if (enabled) fill else fill.copy(alpha = DISABLED))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = AppTheme.colors.onPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = OkType.button, color = AppTheme.colors.onPrimary, textAlign = TextAlign.Center)
    }
}

/** A quieter button beside or inside a card: "No", "How to fix", "Not now". At least 48 dp tall. */
@Composable
fun OkSmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .pressBounce(interaction)
            .clip(shape)
            .background(if (filled) AppTheme.colors.primary else AppTheme.colors.card)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text,
            style = OkType.label,
            color = if (filled) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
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
            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(19.dp)).background(fill),
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(28.dp))
        }
        Text(
            label,
            style = OkType.small.copy(fontSize = 14.sp, fontWeight = OkWeight.Label),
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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OkSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = Shapes.sheet,
        containerColor = AppTheme.colors.card,
        scrimColor = SHEET_SCRIM,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.separator),
            )
        },
    ) {
        // A sheet taller than the screen (many children, several devices) scrolls instead of losing its button.
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                title,
                style = OkType.sheetTitle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp).semantics { heading() },
            )
            content()
            Spacer(Modifier.height(4.dp))
        }
    }
}

private val SHADOW = Color(0xFF5B7BB5)
private const val PRESSED_SCALE = 0.96f
private const val DISABLED = 0.4f

/** Behind an open sheet: the page dims to navy, not grey. */
private val SHEET_SCRIM = Color(0x8014213D)
