package com.shahaabapps.shield.feature.kid

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.ui.isAppDark

/**
 * The character the child chose for themselves on this phone. It is only a
 * picture: it is kept here, changes nothing a parent set, and a photo a parent
 * chose in Watch Dog is still shown instead.
 */
object KidPicture {
    private const val PREFS = "kid_picture"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Their pick, or the one this child always starts with. */
    fun character(context: Context, childId: String): ChildCharacter =
        characterNamed(prefs(context).getString(childId, null)) ?: kidCharacterOf(childId)

    fun pick(context: Context, childId: String, character: ChildCharacter) =
        prefs(context).edit().putString(childId, character.name).apply()

    fun characterNamed(name: String?): ChildCharacter? = ChildCharacter.entries.firstOrNull { it.name == name }
}

private const val PER_ROW = 4

/** "My picture": the characters to pick from. */
@Composable
internal fun KidPictureSheet(
    childId: String,
    current: ChildCharacter,
    hasPhoto: Boolean,
    onPick: (ChildCharacter) -> Unit,
    onDismiss: () -> Unit,
) {
    val color = kidColorOf(childId)
    OkSheet("My picture", onDismiss) {
        Text(
            "Who looks like you?",
            style = OkType.body,
            color = kidColors.muted,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChildCharacter.entries.chunked(PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { character ->
                        OkChoiceTile(
                            selected = character == current,
                            onClick = { onPick(character) },
                            modifier = Modifier.weight(1f).semantics { contentDescription = "Character ${character.ordinal + 1}" },
                        ) {
                            Image(
                                painter = painterResource(character.picture),
                                contentDescription = null,
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(color.from(isAppDark)),
                            )
                        }
                    }
                }
            }
        }
        Text(
            if (hasPhoto) "Your parent chose a photo of you, so it shows instead."
            else "A parent can set a real photo of you in Okiddo. It shows here too.",
            style = OkType.small,
            color = kidColors.muted,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
        )
    }
}

/** The child's character in a circle of their colour, filling the space it is given. */
@Composable
fun KidFace(childId: String, character: ChildCharacter, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(character.picture),
        contentDescription = null,
        modifier = modifier.fillMaxSize().clip(CircleShape).background(kidColorOf(childId).brush(isAppDark)),
    )
}
