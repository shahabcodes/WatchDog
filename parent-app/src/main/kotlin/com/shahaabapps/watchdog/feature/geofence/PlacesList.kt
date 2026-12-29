package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.isHomePlace

/**
 * The Places page (prototype "Places"): the saved places and areas in one card,
 * each opening its own page, "Add a place", then the latest arrivals and
 * departures in a card of their own.
 */
@Composable
internal fun PlacesList(
    geofences: List<Geofence>,
    events: List<GeofenceEvent>,
    /** The child shown: their name and face lead each arrival. */
    childName: String?,
    faceKey: String?,
    /** A place was tapped: its page, where it is changed or deleted. */
    onOpen: (Geofence) -> Unit,
    onAdd: () -> Unit,
    loaded: Boolean = true,
) {
    ListCard(Modifier.tourTarget("places.list")) {
        if (geofences.isEmpty()) {
            Text(
                if (loaded) str(R.string.py_no_places_yet) else str(R.string.p_loading_your_places),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        geofences.forEachIndexed { i, g ->
            if (i > 0) RowLine()
            PlaceRow(g, onOpen = { onOpen(g) })
        }
    }
    PageButton(str(R.string.p_add_a_place), onAdd, icon = OkIcons.Plus)

    if (events.isNotEmpty()) {
        ListCard {
            PageLabel(
                str(R.string.px_latest_arrivals),
                Modifier.padding(top = 12.dp, bottom = 4.dp).tourTarget("places.recent"),
            )
            val places = geofences.associateBy { it.id }
            events.take(LATEST_SHOWN).forEachIndexed { i, e ->
                if (i > 0) RowLine()
                ArrivalRow(e, places[e.geofenceId], childName, faceKey)
            }
        }
    }
}

/** How many arrivals and departures the page lists, newest first. */
private const val LATEST_SHOWN = 5

/** A white card of rows: 26 dp corners, 16 dp at the sides, 6 dp above and below (prototype `.lst`, `.sec`). */
@Composable
internal fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

/** A page's main button: 54 dp, the primary colour, an icon before the words when it has one. */
@Composable
internal fun PageButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressBounce(interaction)
            .clip(Shapes.secondButton)
            .background(AppTheme.colors.primary)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = AppTheme.colors.onPrimary, modifier = Modifier.size(18.dp))
        Text(text, style = OkType.label.copy(fontSize = 17.sp), color = AppTheme.colors.onPrimary, maxLines = 1)
    }
}

/** One arrival or departure: the child's face, what happened, and when at the end. */
@Composable
private fun ArrivalRow(e: GeofenceEvent, place: Geofence?, childName: String?, faceKey: String?) {
    val entered = e.transition == GeofenceTransition.ENTER
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
    ) {
        if (faceKey != null) {
            ChildFace(name = "", childKey = faceKey, modifier = Modifier.padding(horizontal = 5.dp), size = 34.dp)
        } else {
            Icon(
                if (entered) OkIcons.Arrive else OkIcons.Leave,
                contentDescription = null,
                tint = AppTheme.colors.accent,
                modifier = Modifier.padding(horizontal = 10.dp).size(24.dp),
            )
        }
        Text(
            arrivalLine(childName, entered, place?.name, e.geofenceName, home = place != null && isHomePlace(place.name, place.icon)),
            style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
            modifier = Modifier.weight(1f),
        )
        Text(
            eventTime(e.timestampMillis),
            style = OkType.small.copy(fontWeight = FontWeight.Normal),
            color = AppTheme.colors.secondaryLabel,
            maxLines = 1,
        )
    }
}

/** The hairline between two rows, starting after the icon as in the design's lists. */
@Composable
private fun RowLine() {
    Box(Modifier.padding(start = 58.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
}

/** One saved place: its icon on a pale tile, its name, which messages it sends, and the arrow to its page. */
@Composable
private fun PlaceRow(g: Geofence, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).clickable(role = Role.Button, onClick = onOpen).padding(vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(AppTheme.colors.selected),
        ) {
            Icon(PlaceIcons.forKey(g.icon), contentDescription = null, tint = AppTheme.colors.accent)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(g.name.ifBlank { str(R.string.p_new_place) }, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp))
            Text(
                placeMessagesLine(g),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** "Delete "School"?": asked before a place is removed, from this list and from its edit sheet. */
@Composable
internal fun DeletePlaceConfirm(place: Geofence, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = str(R.string.p_delete_x, place.name),
        message = str(R.string.p_this_place_and_its_alerts_will_be),
        confirmText = str(R.string.p_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
