package com.shahaabapps.watchdog.feature.childphoto

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.character.CHARACTERS_PER_ROW
import com.shahaabapps.watchdog.feature.character.CharacterStage
import com.shahaabapps.watchdog.feature.character.CharacterTile
import com.shahaabapps.watchdog.feature.character.ColourChoices
import com.shahaabapps.watchdog.ui.shell.HideMenu
import com.shahaabapps.watchdog.ui.shell.Hue
import com.shahaabapps.watchdog.ui.shell.PinnedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Who the picture page is for, and what they are shown as now. */
internal class PictureOf(
    val name: String,
    /** The child's key: their colour and their character go by it. */
    val key: String,
    val character: ChildCharacter,
    val hasPhoto: Boolean,
    /** The colour they are drawn on now: the one stored with the child, else the one for their place in the family. */
    val colour: ChildColor = ChildColor.BLUE,
)

/** What the picture page can do. Each is the same call the two older pickers made. */
internal class PictureActions(
    /** "Use this character": the character, and the colour when the parent chose another one (else null). */
    val onUseCharacter: (ChildCharacter, ChildColor?) -> Unit,
    /** Reads the photo the parent chose, ready to move and zoom; null when it could not be opened. */
    val openPhoto: suspend (Uri) -> Bitmap?,
    /** "Use picture": the photo, and the square of it that is kept. */
    val onUsePhoto: (Bitmap, CropSquare) -> Unit,
)

private const val TAB_CHARACTER = 0
private const val TAB_PHOTO = 1

/**
 * "Leo's picture": a character or a real photo, chosen under two tabs, each with what the choice
 * looks like above it and the button that saves it at the foot of the page.
 */
@Composable
internal fun PicturePage(child: PictureOf, actions: PictureActions, onBack: () -> Unit) {
    // A full page over Family: no Menu button on it.
    HideMenu()
    var tab by rememberSaveable { mutableIntStateOf(if (child.hasPhoto) TAB_PHOTO else TAB_CHARACTER) }
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.p_x_s_picture, child.name), onBack = onBack)
        CupertinoSegmentedControl(
            options = listOf(str(R.string.py_character), str(R.string.py_real_photo)),
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp),
        )
        if (tab == TAB_CHARACTER) {
            CharacterTab(child, actions.openPhoto, onUse = { character, colour -> actions.onUseCharacter(character, colour); onBack() })
        } else {
            PhotoTab(child, actions.openPhoto, onUse = { picture, square -> actions.onUsePhoto(picture, square); onBack() })
        }
    }
}

/**
 * The chosen character, large, over all of them and "Match a photo"; after a match, over the closest
 * three; then the six colours. "Use this character" saves the choice, for Okiddo Kids too.
 */
@Composable
private fun CharacterTab(child: PictureOf, openPhoto: suspend (Uri) -> Bitmap?, onUse: (ChildCharacter, ChildColor?) -> Unit) {
    val scope = rememberCoroutineScope()
    var chosen by rememberSaveable { mutableStateOf(child.character) }
    var colour by rememberSaveable { mutableStateOf(child.colour) }
    // Null: all of them. A list: the closest to a photo, and empty when no face was seen in it.
    var closest by remember { mutableStateOf<List<ChildCharacter>?>(null) }
    var matching by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !matching) {
            matching = true
            scope.launch {
                // The photo is opened, looked at and let go, all on this phone: it is not saved and not sent.
                val photo = openPhoto(uri)
                if (photo != null) {
                    val found = withContext(Dispatchers.Default) { runCatching { matchCharacters(photo) }.getOrDefault(emptyList()) }
                    photo.recycle()
                    closest = found
                    found.firstOrNull()?.let { chosen = it }
                }
                matching = false
            }
        }
    }
    PinnedPage(
        // A colour the parent did not change is not stored: the child keeps the one they have.
        bottom = { CupertinoPrimaryButton(str(R.string.py_use_this_character), { onUse(chosen, colour.takeIf { it != child.colour }) }) },
    ) {
        CharacterStage(chosen, colour)
        val found = closest
        if (found != null) {
            ClosestCharacters(child.name, found, chosen, onPick = { chosen = it }, onShowAll = { closest = null })
        } else {
            CharacterGrid(
                chosen,
                onPick = { chosen = it },
                matching = matching,
                onMatch = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        }
        Text(
            str(R.string.pf2_colour),
            style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        ColourChoices(colour, onPick = { colour = it })
        // A photo, once there is one, is what shows: the page says so rather than let the choice look lost.
        Note(
            if (child.hasPhoto) str(R.string.p_x_has_a_photo_which_is_shown, child.name)
            else str(R.string.pf2_it_shows_in_okiddo_kids_too_real_photo),
        )
    }
}

/** Every character, four to a row in the design's order, and "Match a photo" filling the last row. */
@Composable
private fun CharacterGrid(chosen: ChildCharacter, onPick: (ChildCharacter) -> Unit, matching: Boolean, onMatch: () -> Unit) {
    val rows = ChildCharacter.inPickerOrder.chunked(CHARACTERS_PER_ROW)
    // "Match a photo" is two tiles wide: it shares the last row when that row has room for it.
    val shares = rows.last().size <= CHARACTERS_PER_ROW / 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        rows.forEachIndexed { index, row ->
            if (shares && index == rows.lastIndex) {
                // As tall as the characters beside it.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CharacterRow(row, CHARACTERS_PER_ROW / 2, chosen, onPick, Modifier.weight(1f))
                    MatchTile(matching, onMatch, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                CharacterRow(row, CHARACTERS_PER_ROW, chosen, onPick, Modifier.fillMaxWidth())
            }
        }
        if (!shares) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MatchTile(matching, onMatch, Modifier.weight(1f).height(MATCH_ALONE))
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Some characters side by side, each as wide as if there were [places] of them. */
@Composable
private fun CharacterRow(
    characters: List<ChildCharacter>,
    places: Int,
    chosen: ChildCharacter,
    onPick: (ChildCharacter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        characters.forEach { character ->
            // Read out as what they look like ("Short dark hair"), as the design names them.
            val label = CHARACTER_LOOKS[character]?.let { str(it.label) } ?: str(R.string.p_character_x, character.ordinal + 1)
            CharacterTile(
                character,
                selected = character == chosen,
                onClick = { onPick(character) },
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
            )
        }
        repeat(places - characters.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** "Match a photo": opens the photo picker; the three closest characters then take the grid's place. */
@Composable
private fun MatchTile(matching: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .clip(MATCH_TILE)
            .background(Hue.YELLOW.fill(dark))
            .clickable(enabled = !matching, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
    ) {
        if (matching) {
            CircularProgressIndicator(color = Hue.YELLOW.ink(dark), strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
        } else {
            Icon(OkIcons.Screen, contentDescription = null, tint = Hue.YELLOW.ink(dark), modifier = Modifier.size(24.dp))
        }
        Text(
            str(R.string.pf_match_a_photo),
            style = OkType.label.copy(fontSize = 15.sp, lineHeight = 17.5.sp),
            fontWeight = OkWeight.Title,
            color = if (dark) MaterialTheme.colorScheme.onBackground else MATCH_INK,
        )
    }
}

/**
 * After a match: "The closest three" over them, or "I can't see a face there" when the middle of
 * the photo was not a face. "Show all" brings every character back.
 */
@Composable
private fun ClosestCharacters(
    childName: String,
    closest: List<ChildCharacter>,
    chosen: ChildCharacter,
    onPick: (ChildCharacter) -> Unit,
    onShowAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                str(if (closest.isEmpty()) R.string.pf_i_cant_see_a_face_there else R.string.pf_the_closest_three),
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                fontWeight = OkWeight.Title,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                str(R.string.pf_show_all),
                style = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp),
                fontWeight = OkWeight.Title,
                color = AppTheme.colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onShowAll)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 6.dp)
                    .wrapContentHeight(),
            )
        }
        if (closest.isEmpty()) {
            Text(str(R.string.pf_try_a_bright_photo_with_the_face), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        } else {
            CharacterRow(closest, closest.size, chosen, onPick, Modifier.fillMaxWidth().selectableGroup())
            Text(str(R.string.pf_tap_the_one_that_looks_most_like_x, childName), style = SMALL, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** A real photo: choose it, move and zoom it, see how it will look, then "Use picture". */
@Composable
private fun PhotoTab(child: PictureOf, openPhoto: suspend (Uri) -> Bitmap?, onUse: (Bitmap, CropSquare) -> Unit) {
    val scope = rememberCoroutineScope()
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var view by remember { mutableStateOf<CropView?>(null) }
    var loading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loading = true
            scope.launch {
                val opened = openPhoto(uri)
                // A photo that could not be opened leaves the page as it was.
                if (opened != null) {
                    view = null
                    picture = opened
                }
                loading = false
            }
        }
    }
    val chosen = picture
    val placed = view
    PinnedPage(
        horizontalAlignment = Alignment.CenterHorizontally,
        bottom = {
            LockedNote()
            CupertinoPrimaryButton(
                str(R.string.p_use_picture),
                onClick = { if (chosen != null && placed != null) onUse(chosen, placed.square()) },
                enabled = chosen != null && placed != null,
            )
        },
    ) {
        if (chosen != null) {
            CropArea(chosen, placed, onView = { view = it }, modifier = Modifier.fillMaxWidth(STAGE_WIDTH))
        } else {
            PhotoStage(child, loading)
        }
        val choose = str(if (chosen != null || child.hasPhoto) R.string.py_choose_another_photo else R.string.p_choose_a_photo)
        ChoosePhotoButton(choose, enabled = !loading) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        Note(str(R.string.pf_drag_the_picture_the_frame_is_what_shows))
        if (chosen != null && placed != null) {
            ZoomSlider(placed.zoom, onZoom = { view = placed.copy(zoom = it).clamped() })
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CropPreview(chosen, placed, side = 92.dp, shape = CircleShape)
                    Text(str(R.string.py_in_okiddo), style = SMALL, color = AppTheme.colors.secondaryLabel)
                }
                MapPinPreview(chosen, placed)
            }
        }
    }
}

/** The picture as the map shows it: in a white ring with a soft shadow, on a small white point. */
@Composable
private fun MapPinPreview(picture: Bitmap, placed: CropView) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // The white ring is outside the face, as the map's is.
        Box(Modifier.softShadow(10.dp, CircleShape).clip(CircleShape).background(Color.White).padding(PIN_RING)) {
            CropPreview(picture, placed, side = PIN_FACE, shape = CircleShape)
        }
        Canvas(Modifier.size(width = PIN_POINT * 2, height = PIN_POINT)) {
            val point = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2, size.height)
                close()
            }
            drawPath(point, Color.White)
        }
    }
}

/** Before a photo is chosen: the photo the child has now, or an empty frame. */
@Composable
private fun PhotoStage(child: PictureOf, loading: Boolean) {
    val ground = if (child.hasPhoto) CROP_BACK else EMPTY_BACK
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth(STAGE_WIDTH).aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(ground),
    ) {
        when {
            loading -> CircularProgressIndicator(color = AppTheme.colors.accent)
            child.hasPhoto -> ChildFace(child.name, child.key, size = 168.dp)
            else -> EmptyPhotoFrame()
        }
    }
}

/** "Zoom", and a bar from the whole picture to as close as it goes. */
@Composable
private fun ColumnScope.ZoomSlider(zoom: Float, onZoom: (Float) -> Unit) {
    val name = str(R.string.py_zoom)
    Text(
        name,
        style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.align(Alignment.Start),
    )
    ZoomBar(zoom, name, onZoom)
}

/** "Choose a photo": the soft button, its picture mark in coral. */
@Composable
private fun ChoosePhotoButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(Shapes.secondButton)
            .background(AppTheme.colors.softButton)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        Icon(OkIcons.Picture, contentDescription = null, tint = Hue.CORAL.ink(AppTheme.colors.dark), modifier = Modifier.size(24.dp))
        Text(
            text,
            style = OkType.button.copy(fontSize = 17.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/** A small centred line in second text. */
@Composable
private fun Note(text: String) {
    Text(text, style = SMALL, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/** How much of the page's width the photo takes. */
private const val STAGE_WIDTH = 0.8f

/** The dimmed ground round the empty frame. */
private val EMPTY_BACK = Color(0xFF748198)
private val SMALL = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp)

private val MATCH_TILE = RoundedCornerShape(22.dp)
private val MATCH_INK = Color(0xFF14213D)

/** How tall "Match a photo" is when it has a row to itself. */
private val MATCH_ALONE = 64.dp

/** The map's pin: the face, the white ring round it and the point under it. */
private val PIN_FACE = 64.dp
private val PIN_RING = 4.dp
private val PIN_POINT = 9.dp
