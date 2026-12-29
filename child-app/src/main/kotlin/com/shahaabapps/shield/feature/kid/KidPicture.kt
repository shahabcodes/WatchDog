package com.shahaabapps.shield.feature.kid

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LocalChildCharacters
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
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

/**
 * "My picture" on a page of its own: the child large on their colour, the characters to pick
 * from, and "Done". A pick is kept at once; "Done" and Back only leave.
 */
@Composable
internal fun KidPicturePage(childId: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var character by remember { mutableStateOf(KidPicture.character(context, childId)) }
    val photo by hiltViewModel<KidPhotoViewModel>().photo.collectAsStateWithLifecycle()
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.k_my_picture), onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
        ) {
            PictureStage(KidLook(childId, character, photo))
            if (photo == null) {
                KidLabel(str(R.string.k_who_looks_like_you))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                    ChildCharacter.entries.chunked(PER_ROW).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { choice ->
                                CharacterChoice(choice, selected = choice == character, modifier = Modifier.weight(1f)) {
                                    KidPicture.pick(context, childId, choice)
                                    character = choice
                                }
                            }
                            repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            KidNote(
                OkIcons.Picture,
                KidHues.Coral,
                if (photo != null) str(R.string.k_your_parent_chose_a_photo_of_you) else str(R.string.k_a_parent_can_set_a_real_photo_of),
            )
        }
        OkButton(
            str(R.string.k_done),
            onClick = onBack,
            modifier = Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        )
    }
}

/** The child, large, on their own colour with two pale rings behind. */
@Composable
private fun PictureStage(look: KidLook) {
    val ring = Color.White
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(STAGE_HEIGHT)
            .clip(RoundedCornerShape(32.dp))
            .background(kidColorOf(look.childId).brush(isAppDark))
            .drawBehind {
                val centre = Offset(size.width / 2, RING_TOP.toPx() + RING_1.toPx())
                drawCircle(ring.copy(alpha = RING_1_ALPHA), RING_1.toPx(), centre)
                drawCircle(ring.copy(alpha = RING_2_ALPHA), RING_2.toPx(), centre)
            },
    ) {
        CompositionLocalProvider(
            LocalChildPhotos provides (look.photo?.let { mapOf(look.childId to it) } ?: emptyMap()),
            LocalChildCharacters provides mapOf(look.childId to look.character),
        ) {
            ChildFigure(
                childKey = look.childId,
                width = STAGE_HEIGHT,
                fade = false,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (look.photo != null) 28.dp else 0.dp),
            )
        }
    }
}

/** One character to pick: a white tile with a thin line, blue-edged on pale blue when it is the one chosen. */
@Composable
private fun CharacterChoice(character: ChildCharacter, selected: Boolean, modifier: Modifier = Modifier, onPick: () -> Unit) {
    val name = str(R.string.k_character_x, character.ordinal + 1)
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .aspectRatio(CHOICE_RATIO)
            .clip(Shapes.tile)
            .background(if (selected) kidColors.chip else kidColors.card)
            .border(if (selected) 3.dp else 1.5.dp, if (selected) CHOSEN else kidColors.line, Shapes.tile)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
            .semantics { contentDescription = name },
    ) {
        Image(painter = painterResource(character.picture), contentDescription = null, modifier = Modifier.fillMaxWidth())
    }
}

private val STAGE_HEIGHT = 236.dp
private val RING_TOP = 6.dp
private val RING_1 = 180.dp
private val RING_2 = 120.dp
private const val RING_1_ALPHA = 0.16f
private const val RING_2_ALPHA = 0.18f
private const val CHOICE_RATIO = 1f / 1.02f
private val CHOSEN = Color(0xFF2468EE)

/** The child's character in a circle of their colour, filling the space it is given. */
@Composable
fun KidFace(childId: String, character: ChildCharacter, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(character.picture),
        contentDescription = null,
        modifier = modifier.fillMaxSize().clip(CircleShape).background(kidColorOf(childId).brush(isAppDark)),
    )
}
