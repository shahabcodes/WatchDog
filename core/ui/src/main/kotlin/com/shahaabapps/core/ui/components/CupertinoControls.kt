package com.shahaabapps.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes

/**
 * The app's switch: a 58 by 32 dp track, green when on, with a white thumb that
 * springs across. Pass a null [onCheckedChange] when the whole row is
 * `toggleable` (so TalkBack reads the row's label with the switch state).
 */
@Composable
fun CupertinoSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val still = rememberReducedMotion()
    val at by animateFloatAsState(
        if (checked) 1f else 0f,
        if (still) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "switch",
    )
    val track by animateColorAsState(
        when {
            checked -> SWITCH_ON
            AppTheme.colors.dark -> SWITCH_OFF_DARK
            else -> SWITCH_OFF_LIGHT
        },
        if (still) snap() else tween(SWITCH_FADE_MS),
        label = "track",
    )
    val tap = if (onCheckedChange == null) {
        Modifier
    } else {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = onCheckedChange,
            )
    }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .then(tap)
            .requiredSize(width = SWITCH_WIDTH, height = SWITCH_HEIGHT)
            .graphicsLayer { alpha = if (enabled) 1f else SWITCH_DISABLED }
            .clip(CircleShape)
            .background(track),
    ) {
        Box(
            Modifier
                .offset { IntOffset((SWITCH_INSET + SWITCH_TRAVEL * at).roundToPx(), 0) }
                .size(SWITCH_THUMB)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/**
 * The app's main action: a filled, full-width blue button, 60 dp tall with 21 dp
 * corners and 18 sp words. With [big] false it is the design's plain button, the
 * one in sheets and on setup steps: 54 dp tall, 18 dp corners, 17 sp words.
 */
@Composable
fun CupertinoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    big: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed && enabled) 0.96f else 1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "btnScale",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (big) 60.dp else 54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(if (big) Shapes.mainButton else Shapes.secondButton)
            .background(if (enabled) AppTheme.colors.primary else AppTheme.colors.primary.copy(alpha = 0.4f))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = if (big) 15.dp else 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = AppTheme.colors.onPrimary,
            style = if (big) OkType.button else OkType.button.copy(fontSize = 17.sp),
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A button that is only words, under the main one: "Not now", "Skip". As tall as a
 * plain button (54 dp), 17 sp bold in the second-text colour, centred.
 */
@Composable
fun CupertinoTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val color = if (destructive) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(Shapes.secondButton)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(
            text = text,
            color = color,
            textAlign = TextAlign.Center,
            style = OkType.button.copy(fontSize = 17.sp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 13.dp),
        )
    }
}

/** A switch that is on: green in both themes, with a white thumb. */
private val SWITCH_ON = Color(0xFF1FAF73)
private val SWITCH_OFF_LIGHT = Color(0xFFC6D0DF)
private val SWITCH_OFF_DARK = Color(0xFF41527E)

/** The track takes this long to change colour. */
private const val SWITCH_FADE_MS = 200
private val SWITCH_WIDTH = 58.dp
private val SWITCH_HEIGHT = 32.dp
private val SWITCH_THUMB = 26.dp
private val SWITCH_INSET = 3.dp
private val SWITCH_TRAVEL = 26.dp
private const val SWITCH_DISABLED = 0.45f
