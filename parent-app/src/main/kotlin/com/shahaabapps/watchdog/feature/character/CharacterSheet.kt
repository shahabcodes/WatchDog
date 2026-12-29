package com.shahaabapps.watchdog.feature.character

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R

/** Pick the character a child is shown as. It applies at once; a photo, when set, still wins. */
@Composable
fun CharacterSheet(
    childName: String,
    childKey: String,
    current: ChildCharacter,
    hasPhoto: Boolean,
    onPick: (ChildCharacter) -> Unit,
    onDismiss: () -> Unit,
) {
    OkSheet(str(R.string.p_x_s_picture, childName), onDismiss) {
        CharacterStage(current, childColorOf(childKey))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp).selectableGroup()) {
            // All ten, in the design's order; a row that is not full keeps its tiles the same size.
            ChildCharacter.inPickerOrder.chunked(CHARACTERS_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { character ->
                        val label = str(R.string.p_character_x, ChildCharacter.inPickerOrder.indexOf(character) + 1)
                        CharacterTile(
                            character,
                            selected = character == current,
                            onClick = { onPick(character) },
                            modifier = Modifier.weight(1f).semantics { contentDescription = label },
                        )
                    }
                    repeat(CHARACTERS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Text(
            if (hasPhoto) str(R.string.p_x_has_a_photo_which_is_shown, childName)
            else str(R.string.pf2_it_shows_in_okiddo_kids_too_family),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
        )
    }
}

/** The chosen character, large, on the child's own colour with two pale rings behind. */
@Composable
internal fun CharacterStage(character: ChildCharacter, color: ChildColor) {
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .fillMaxWidth()
            .height(STAGE_HEIGHT)
            .clip(RoundedCornerShape(32.dp))
            // The strong colour of the child, the same in light and dark: the character stands in front of it.
            .background(Brush.linearGradient(listOf(color.ink(false), color.to(false)))),
    ) {
        // Two pale discs behind the character, their middles near the bottom edge.
        Box(Modifier.requiredSize(RING_OUTER).offset(y = RING_OUTER_DROP).clip(CircleShape).background(RING))
        Box(Modifier.requiredSize(RING_INNER).offset(y = RING_INNER_DROP).clip(CircleShape).background(RING))
        Image(
            painter = painterResource(character.picture),
            contentDescription = null,
            modifier = Modifier.size(STAGE_HEIGHT),
        )
    }
}

/** One character to choose: a white tile with a thin edge; the chosen one is pale blue with a blue edge. */
@Composable
internal fun CharacterTile(character: ChildCharacter, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val edge = if (selected) {
        Modifier.border(3.dp, AppTheme.colors.accent, TILE)
    } else {
        Modifier.border(1.5.dp, AppTheme.colors.separator, TILE)
    }
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .aspectRatio(TILE_ASPECT)
            .clip(TILE)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.card)
            .then(edge)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Image(
            painter = painterResource(character.picture),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        )
    }
}

internal const val CHARACTERS_PER_ROW = 4
private val TILE = RoundedCornerShape(22.dp)
private const val TILE_ASPECT = 1f / 1.02f
private val STAGE_HEIGHT = 236.dp
private val RING_OUTER = 340.dp
private val RING_OUTER_DROP = 100.dp
private val RING_INNER = 240.dp
private val RING_INNER_DROP = 90.dp
private val RING = Color.White.copy(alpha = 0.14f)
