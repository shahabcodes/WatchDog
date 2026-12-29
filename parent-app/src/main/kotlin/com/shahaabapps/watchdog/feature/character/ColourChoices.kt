package com.shahaabapps.watchdog.feature.character

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.R

/**
 * The six colours a child can have, as the round swatches "My colour" shows in Okiddo Kids: each
 * runs from the colour's pale end to its strong tone, and the chosen one has a ring and a tick.
 */
@Composable
internal fun ColourChoices(chosen: ChildColor, onPick: (ChildColor) -> Unit, modifier: Modifier = Modifier) {
    val ring = MaterialTheme.colorScheme.onBackground
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = modifier.fillMaxWidth().selectableGroup()) {
        ChildColor.entries.forEach { choice ->
            val selected = choice == chosen
            val name = str(R.string.pf2_colour_x, (choice.ordinal + 1).toString())
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(SWATCH)
                    .drawBehind {
                        // The ring sits outside the swatch, a small gap away.
                        val radius = size.minDimension / 2 + RING_GAP.toPx() + RING_WIDTH.toPx() / 2
                        if (selected) drawCircle(ring, radius = radius, style = Stroke(RING_WIDTH.toPx()))
                    }
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(choice.from(false), SWATCH_STRONG.getValue(choice))))
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onPick(choice) })
                    .semantics { contentDescription = name },
            ) {
                if (selected) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** The strong tone of each colour, the same as on the child's own swatches. */
private val SWATCH_STRONG = mapOf(
    ChildColor.BLUE to Color(0xFF2F7BFF),
    ChildColor.CORAL to Color(0xFFFF6B57),
    ChildColor.GREEN to Color(0xFF19B98A),
    ChildColor.VIOLET to Color(0xFF7F69F2),
    ChildColor.YELLOW to Color(0xFFE09A12),
    ChildColor.PINK to Color(0xFFF0568F),
)

private val SWATCH = 48.dp
private val RING_GAP = 3.dp
private val RING_WIDTH = 3.dp
