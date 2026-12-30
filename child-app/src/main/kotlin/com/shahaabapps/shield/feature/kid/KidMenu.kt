package com.shahaabapps.shield.feature.kid

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.isAppDark

/** Room the floating Menu pill takes at the bottom of each page, so the last card clears it. */
internal val LocalKidMenuInset = compositionLocalOf { 0.dp }

internal val KID_MENU_INSET = 112.dp

/** One place the Menu goes to. */
internal data class KidMenuEntry(
    val label: String,
    val line: String,
    val icon: ImageVector,
    val selected: Boolean,
    val hue: KidHue = KidHues.Blue,
    val onClick: () -> Unit,
)

private val PILL = Color(0xFF14213D)
private val SCRIM = Color(0x6B0E1730)
private val CARD_SHAPE = RoundedCornerShape(32.dp)
private val ENTRY_SHAPE = RoundedCornerShape(24.dp)
private val CHOSEN = Color(0xFF2468EE)
private val ENTRY_DARK = Color(0xFF22305A)
private val ENTRY_LINE = Color(0xFF46526B)
private const val PER_ROW = 2
private const val FADE_FULL = 0.62f

// The card comes up from the pill: it fades in quickly while it rises and grows, landing a little past and back.
private val CardEasing = CubicBezierEasing(0.2f, 1.2f, 0.4f, 1f)
private const val CARD_FADE_MS = 160
private const val CARD_MOVE_MS = 280
private const val CARD_FROM_SCALE = 0.95f
private val CARD_RISE = 18.dp
private val CARD_FOOT = TransformOrigin(0.5f, 1f)

/** A place in the menu grows a little under the finger. */
private const val ENTRY_PRESSED_SCALE = 1.06f
private const val ENTRY_PRESS_MS = 140

/** How the card of places arrives; nothing moves when the phone asks for less motion. */
@Composable
private fun cardEnter(): EnterTransition {
    if (rememberReducedMotion()) return EnterTransition.None
    val rise = with(LocalDensity.current) { CARD_RISE.roundToPx() }
    return fadeIn(tween(CARD_FADE_MS)) +
        slideInVertically(tween(CARD_MOVE_MS, easing = CardEasing)) { rise } +
        scaleIn(tween(CARD_MOVE_MS, easing = CardEasing), initialScale = CARD_FROM_SCALE, transformOrigin = CARD_FOOT)
}

/** The same way back down. */
@Composable
private fun cardExit(): ExitTransition {
    if (rememberReducedMotion()) return ExitTransition.None
    val rise = with(LocalDensity.current) { CARD_RISE.roundToPx() }
    return fadeOut(tween(CARD_FADE_MS)) +
        slideOutVertically(tween(CARD_MOVE_MS, easing = CardEasing)) { rise } +
        scaleOut(tween(CARD_MOVE_MS, easing = CardEasing), targetScale = CARD_FROM_SCALE, transformOrigin = CARD_FOOT)
}

/**
 * The floating "Menu" pill at the bottom of Shield, and the card of pages it
 * opens. Tapping outside the card, or the pill again, closes it.
 */
@Composable
internal fun KidMenu(
    open: Boolean,
    entries: List<KidMenuEntry>,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    fade: Color = kidColors.bg,
) {
    Box(modifier.fillMaxSize()) {
        // The page fades out under the pill, so words never run into it.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(KID_MENU_INSET)
                .background(Brush.verticalGradient(0f to fade.copy(alpha = 0f), FADE_FULL to fade)),
        )
        AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(SCRIM)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = str(R.string.k_close_menu),
                        onClick = onToggle,
                    ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            AnimatedVisibility(open, enter = cardEnter(), exit = cardExit()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .softShadow(16.dp, CARD_SHAPE)
                        .clip(CARD_SHAPE)
                        .background(kidColors.card)
                        .padding(14.dp)
                        .selectableGroup(),
                ) {
                    entries.chunked(PER_ROW).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            row.forEach { MenuEntry(it, Modifier.weight(1f)) }
                            repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            // Navy with white words; in dark it turns over to white with navy words.
            val pillFill = if (isAppDark) Color.White else PILL
            val pillInk = if (isAppDark) PILL else Color.White
            val pillPress = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .pressBounce(pillPress)
                    .softShadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(pillFill)
                    .clickable(interactionSource = pillPress, indication = LocalIndication.current, role = Role.Button, onClick = onToggle)
                    .semantics { stateDescription = if (open) str(R.string.k_open) else str(R.string.k_closed) }
                    .heightIn(min = 56.dp)
                    .padding(start = 21.dp, end = 26.dp),
            ) {
                val icon = if (open) OkIcons.Close else OkIcons.Menu
                Icon(icon, contentDescription = null, tint = pillInk, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    if (open) str(R.string.k_close) else str(R.string.k_menu),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = pillInk,
                )
            }
        }
    }
}

@Composable
private fun MenuEntry(entry: KidMenuEntry, modifier: Modifier = Modifier) {
    val dark = isAppDark
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val grown = pressed && !rememberReducedMotion()
    val scale by animateFloatAsState(if (grown) ENTRY_PRESSED_SCALE else 1f, tween(ENTRY_PRESS_MS), label = "menuEntry")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(ENTRY_SHAPE)
            .background(if (dark) ENTRY_DARK else entry.hue.bg)
            .then(if (entry.selected) Modifier.border(2.5.dp, CHOSEN, ENTRY_SHAPE) else Modifier)
            // A tab, so TalkBack says which one is selected.
            .selectable(
                selected = entry.selected,
                interactionSource = press,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = entry.onClick,
            )
            .semantics { contentDescription = "${entry.label}, ${entry.line}" }
            .heightIn(min = 78.dp)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        Icon(entry.icon, contentDescription = null, tint = entry.hue.ink, modifier = Modifier.size(31.dp))
        Column {
            Text(entry.label, fontSize = 17.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Bold, color = kidColors.ink)
            Text(
                entry.line,
                fontSize = 14.5.sp,
                lineHeight = 17.5.sp,
                color = if (dark) kidColors.muted else ENTRY_LINE,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}
