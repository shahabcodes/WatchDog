package com.shahaabapps.core.ui.tour

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import kotlin.math.roundToInt

/** Lays the tour's card across the bottom of the screen, or across the top when the target is down there. */
@Composable
internal fun TourBubbleLayout(hole: Rect, still: Boolean, content: @Composable () -> Unit) {
    val insets = WindowInsets.safeDrawing
    // It glides between the two places; the end it stands at stays put while its words change.
    var high by remember { mutableStateOf<Boolean?>(null) }
    val up = remember { Animatable(0f) }
    var stands by remember { mutableStateOf(false) }
    LaunchedEffect(high) {
        val to = if (high ?: return@LaunchedEffect) 1f else 0f
        if (still || !stands) up.snapTo(to) else up.animateTo(to, tween(GLIDE_MS))
        stands = true
    }
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val room = BubbleRoom(
            top = insets.getTop(this) + CARD_EDGE.roundToPx(),
            bottom = h - maxOf(insets.getBottom(this) + CARD_EDGE.roundToPx(), CARD_LOW.roundToPx()),
        )
        val wide = (w - 2 * CARD_SIDE.roundToPx()).coerceIn(0, CARD_WIDEST.roundToPx())
        val card = measurables[0].measure(Constraints(minWidth = wide, maxWidth = wide))
        val low = (room.bottom - card.height).coerceAtLeast(room.top)
        val y = placeBubble(hole, room, card.height)
        high = y < low
        layout(w, h) {
            card.place((w - card.width) / 2, if (!stands) y else low + ((room.top - low) * up.value).roundToInt())
        }
    }
}

/** The tour's card: what the lit part is for, then "Close", how far the tour is, and "Next" ("Done" on the last step). */
@Composable
internal fun TourBubble(tour: TourController, shown: Shown) {
    val step = shown.step
    val last = shown.index == shown.count - 1
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = AppTheme.colors.card,
        shadowElevation = 14.dp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp)) {
            Text(
                step.title,
                style = OkType.childName.copy(fontSize = 19.sp, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                step.text,
                style = OkType.body.copy(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 5.dp),
            )
            val link = tour.finalLink
            if (last && link != null) {
                CardTextButton(link, AppTheme.colors.accent, Modifier.padding(top = 4.dp)) { tour.end(TourExit.FinalLink) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                CardTextButton(str(R.string.qm_tour_close), AppTheme.colors.accent) { tour.skip() }
                Text(
                    str(R.string.qm_tour_x_of_x, shown.index + 1, shown.count),
                    style = OkType.body,
                    color = AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                NextButton(str(if (last) R.string.ui_done else R.string.ui_next)) { tour.next() }
            }
        }
    }
}

@Composable
private fun NextButton(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 50.dp)
            .pressBounce(interaction)
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.primary)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(text, style = OkType.button.copy(fontSize = 17.sp), color = AppTheme.colors.onPrimary, maxLines = 1)
    }
}

@Composable
private fun CardTextButton(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(end = 14.dp),
    ) {
        Text(text, color = color, style = OkType.label)
    }
}

/** The card's distance from the sides, from the status bar and the system's own bar, and from the screen's bottom at least. */
private val CARD_SIDE = 14.dp
private val CARD_EDGE = 12.dp
private val CARD_LOW = 26.dp

private const val GLIDE_MS = 260

/** On a tablet or a phone on its side the card stays this wide, in the middle. */
private val CARD_WIDEST = 480.dp
