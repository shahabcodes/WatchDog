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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LocalChildCharacters
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.isAppDark

/**
 * This phone's copy of the child's character and colour: what the child chose here, or what is
 * stored with the child once that has been read (see [KidLookChoice]). It is only a picture: it
 * changes nothing a parent set, and a photo a parent chose in Okiddo is still shown instead.
 */
object KidPicture {
    private const val PREFS = "kid_picture"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The one kept on this phone (their choice here, or the stored one once read), or the one this child always starts with. */
    fun character(context: Context, childId: String): ChildCharacter =
        characterNamed(prefs(context).getString(childId, null)) ?: kidCharacterOf(childId)

    fun characterNamed(name: String?): ChildCharacter? = ChildCharacter.entries.firstOrNull { it.name == name }

    /** The character to draw for [child]: the one stored with them, else this phone's, else the one they start with. */
    fun character(context: Context, child: ChildAccount): ChildCharacter =
        kidCharacterFor(child.profile.character, prefs(context).getString(child.childId, null), child.childId)

    /** The colour to draw for [child]: the one stored with them, else this phone's, else the one they start with. */
    fun colour(context: Context, child: ChildAccount): ChildColor =
        kidColourFor(child.profile.colour, prefs(context).getString(COLOUR_KEY + child.childId, null), child.childId)

    /** This phone's copy, by name, for [KidLookChoice]. */
    internal fun keeper(context: Context): KidLookKeeper = object : KidLookKeeper {
        private val kept = prefs(context)
        override fun character(childId: String): String? = kept.getString(childId, null)
        override fun colour(childId: String): String? = kept.getString(COLOUR_KEY + childId, null)
        override fun keepCharacter(childId: String, name: String) = kept.edit().putString(childId, name).apply()
        override fun keepColour(childId: String, name: String) = kept.edit().putString(COLOUR_KEY + childId, name).apply()
    }

    /**
     * The colour kept on this phone (the child's own choice here, or the stored one once read),
     * or the one this child always starts with. Like the character it is only a look and
     * changes nothing a parent set.
     */
    fun colour(context: Context, childId: String): ChildColor =
        colourNamed(prefs(context).getString(COLOUR_KEY + childId, null)) ?: kidColorOf(childId)

    fun colourNamed(name: String?): ChildColor? = ChildColor.entries.firstOrNull { it.name == name }

    /** Kept beside the character, which is stored under the child's id alone. */
    private const val COLOUR_KEY = "colour:"

    /**
     * Remembers [mark] as the photo this phone showed last; true when it had shown another one
     * before. The first photo a phone ever reads is not news: it may only have been opened late.
     */
    internal fun photoChanged(context: Context, childId: String, mark: Int): Boolean {
        val key = PHOTO_KEY + childId
        val kept = prefs(context)
        val known = kept.contains(key)
        val before = kept.getInt(key, 0)
        if (!known || before != mark) kept.edit().putInt(key, mark).apply()
        return newPhoto(known, before, mark)
    }

    private const val PHOTO_KEY = "photo:"
}

/** Whether [mark] is a photo other than the one shown last ([before], when one is [known]). */
internal fun newPhoto(known: Boolean, before: Int, mark: Int): Boolean = known && before != mark

private const val PER_ROW = 4

/**
 * "My picture" on a page of its own: the child large on their colour, the characters to pick
 * from, and "Done". A pick is kept at once and stored for the parents' app; "Done" and Back only leave.
 */
@Composable
internal fun KidPicturePage(child: ChildAccount, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val childId = child.childId
    val picture: KidPictureViewModel = hiltViewModel()
    // What is stored with the child (a parent may change it while this page is open), else this phone's own.
    var character by remember(child.profile.character) { mutableStateOf(KidPicture.character(context, child)) }
    var colour by remember(child.profile.colour) { mutableStateOf(KidPicture.colour(context, child)) }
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
            PictureStage(KidLook(childId, character, photo), colour)
            if (photo == null) {
                KidLabel(str(R.string.k_who_looks_like_you))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                    ChildCharacter.inPickerOrder.chunked(PER_ROW).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { choice ->
                                CharacterChoice(choice, selected = choice == character, modifier = Modifier.weight(1f)) {
                                    picture.pick(childId, choice)
                                    character = choice
                                }
                            }
                            repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            KidLabel(str(R.string.kf_my_colour))
            ColourChoices(colour) {
                picture.pickColour(childId, it)
                colour = it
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
private fun PictureStage(look: KidLook, colour: ChildColor) {
    val ring = Color.White
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(STAGE_HEIGHT)
            .clip(RoundedCornerShape(32.dp))
            // The strong colour of the child, the same in light and dark: the character stands in front of it.
            .background(Brush.linearGradient(listOf(colour.ink(false), colour.to(false))))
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

/** "My colour": the six colours as round swatches across the page; the chosen one has a ring and a tick. */
@Composable
private fun ColourChoices(chosen: ChildColor, onPick: (ChildColor) -> Unit) {
    val ring = kidColors.ink
    val side = with(LocalDensity.current) { SWATCH.toPx() }
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().selectableGroup(),
    ) {
        ChildColor.entries.forEach { choice ->
            val selected = choice == chosen
            val name = str(R.string.kf_colour_x, (choice.ordinal + 1).toString())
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
                    .background(swatchBrush(choice, side))
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onPick(choice) })
                    .semantics { contentDescription = name },
            ) {
                if (selected) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** A swatch runs from the colour's pale end to its strong one, down and a little to the side (the design's 150 degrees). */
private fun swatchBrush(colour: ChildColor, side: Float): Brush = Brush.linearGradient(
    0f to colour.from(false),
    SWATCH_STRONG_AT to swatchStrong(colour),
    1f to swatchStrong(colour),
    start = Offset(side * SWATCH_SLANT, 0f),
    end = Offset(side * (1f - SWATCH_SLANT), side),
)

/** The strong tone of each colour, as the design's swatches have it. */
internal fun swatchStrong(colour: ChildColor): Color = SWATCH_STRONG.getValue(colour)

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
private const val SWATCH_STRONG_AT = 0.6f
private const val SWATCH_SLANT = 0.2f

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
    val context = LocalContext.current
    val colour = remember(childId) { KidPicture.colour(context, childId) }
    Image(
        painter = painterResource(character.picture),
        contentDescription = null,
        modifier = modifier.fillMaxSize().clip(CircleShape).background(colour.brush(isAppDark)),
    )
}
