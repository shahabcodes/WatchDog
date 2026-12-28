package com.shahaabapps.watchdog.feature.character

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.OkChoiceTile
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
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
    val color = childColorOf(childKey)
    OkSheet(str(R.string.p_x_s_picture, childName), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChildCharacter.entries.chunked(PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { character ->
                        OkChoiceTile(
                            selected = character == current,
                            onClick = { onPick(character) },
                            modifier = Modifier.weight(1f).semantics { contentDescription = str(
                                R.string.p_character_x,
                                character.ordinal + 1,
                            ) },
                        ) {
                            Image(
                                painter = painterResource(character.picture),
                                contentDescription = null,
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(color.from(AppTheme.colors.dark)),
                            )
                        }
                    }
                }
            }
        }
        Text(
            if (hasPhoto) str(R.string.p_x_has_a_photo_which_is_shown, childName)
            else str(R.string.p_saved_on_this_phone_to_use_a_photo),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
        )
    }
}

private const val PER_ROW = 4
