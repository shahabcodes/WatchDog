package com.shahaabapps.watchdog.feature.childphoto

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.character.CHARACTERS_PER_ROW
import com.shahaabapps.watchdog.feature.character.CharacterStage
import com.shahaabapps.watchdog.feature.character.CharacterTile
import com.shahaabapps.watchdog.ui.shell.HideMenu
import com.shahaabapps.watchdog.ui.shell.PinnedPage
import kotlinx.coroutines.launch

/** Who the picture page is for, and what they are shown as now. */
internal class PictureOf(
    val name: String,
    /** The child's key: their colour and their character go by it. */
    val key: String,
    val character: ChildCharacter,
    val hasPhoto: Boolean,
)

/** What the picture page can do. Each is the same call the two older pickers made. */
internal class PictureActions(
    /** "Use this character". */
    val onUseCharacter: (ChildCharacter) -> Unit,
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
            CharacterTab(child, onUse = { actions.onUseCharacter(it); onBack() })
        } else {
            PhotoTab(child, actions.openPhoto, onUse = { picture, square -> actions.onUsePhoto(picture, square); onBack() })
        }
    }
}

/** The chosen character, large, over all of them; "Use this character" saves the choice. */
@Composable
private fun CharacterTab(child: PictureOf, onUse: (ChildCharacter) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(child.character) }
    PinnedPage(
        bottom = { CupertinoPrimaryButton(str(R.string.py_use_this_character), { onUse(chosen) }) },
    ) {
        CharacterStage(chosen, childColorOf(child.key))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
            ChildCharacter.entries.chunked(CHARACTERS_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { character ->
                        val label = str(R.string.p_character_x, character.ordinal + 1)
                        CharacterTile(
                            character,
                            selected = character == chosen,
                            onClick = { chosen = character },
                            modifier = Modifier.weight(1f).semantics { contentDescription = label },
                        )
                    }
                }
            }
        }
        // A photo, once there is one, is what shows: the page says so rather than let the choice look lost.
        Note(
            if (child.hasPhoto) str(R.string.p_x_has_a_photo_which_is_shown, child.name)
            else str(R.string.p_saved_on_this_phone_to_use_a_photo),
        )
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
            Note(str(R.string.p_stored_encrypted_for_every_parent))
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
        OkSoftButton(
            str(if (chosen != null || child.hasPhoto) R.string.py_choose_another_photo else R.string.p_choose_a_photo),
            { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !loading,
        )
        if (chosen != null && placed != null) {
            Note(str(R.string.p_drag_the_picture_and_pinch_to_zoom))
            ZoomSlider(placed.zoom, onZoom = { view = placed.copy(zoom = it).clamped() })
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CropPreview(chosen, placed, side = 92.dp, shape = CircleShape)
                    Text(str(R.string.py_in_okiddo), style = SMALL, color = AppTheme.colors.secondaryLabel)
                }
                // On the map the picture is small, inside a white ring.
                CropPreview(chosen, placed, side = 44.dp, shape = CircleShape, modifier = Modifier.border(3.dp, Color.White, CircleShape))
            }
        }
    }
}

/** Before a photo is chosen: the photo the child has now, or an empty frame. */
@Composable
private fun PhotoStage(child: PictureOf, loading: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth(STAGE_WIDTH).aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(CROP_BACK),
    ) {
        when {
            loading -> CircularProgressIndicator(color = AppTheme.colors.accent)
            child.hasPhoto -> ChildFace(child.name, child.key, size = 168.dp)
            else -> Icon(OkIcons.Picture, contentDescription = null, tint = PLACEHOLDER, modifier = Modifier.size(56.dp))
        }
    }
}

/** "Zoom", and a slider from the whole picture to as close as it goes. */
@Composable
private fun ColumnScope.ZoomSlider(zoom: Float, onZoom: (Float) -> Unit) {
    val name = str(R.string.py_zoom)
    Text(
        name,
        style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.align(Alignment.Start),
    )
    Slider(
        value = zoom,
        onValueChange = onZoom,
        valueRange = 1f..MAX_ZOOM,
        colors = SliderDefaults.colors(
            thumbColor = AppTheme.colors.accent,
            activeTrackColor = AppTheme.colors.accent,
            inactiveTrackColor = AppTheme.colors.soft,
        ),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
    )
}

/** A small centred line in second text. */
@Composable
private fun Note(text: String) {
    Text(text, style = SMALL, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/** How much of the page's width the photo takes. */
private const val STAGE_WIDTH = 0.8f
private val PLACEHOLDER = Color(0xFF7FA6E8)
private val SMALL = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp)
