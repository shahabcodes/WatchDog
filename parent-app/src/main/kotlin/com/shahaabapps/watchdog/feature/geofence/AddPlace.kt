package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.GeoPoint
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.OkChoiceTile
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MapStyle
import kotlinx.coroutines.launch

/**
 * The sheets of adding a place: "What do you want to add?", then naming a new
 * place (half-height, so its radius circle stays visible) or a drawn area.
 * [onLeaveToday] switches to Live so the map is tappable to place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPlaceSheets(
    draft: PlaceDraft,
    childName: String?,
    /** The map's look, for the small map at the top of the area sheet. */
    mapStyle: MapStyle,
    onLeaveToday: () -> Unit,
    /** A Today stop's New place sheet closed unsaved: back to Today, where it came from. */
    onBackToToday: () -> Unit,
    onSaveCircle:
    (name: String, lat: Double, lng: Double, radius: Float, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
    onSaveArea: (name: String, points: List<GeoPoint>, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    // "What do you want to add?" sheet (compact picker on the map)
    if (draft.showCategorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { draft.showCategorySheet = false }, sheetState = sheetState) {
            TourLayer()
            // Only the type being placed right now shows as picked; otherwise a
            // fresh choice (no "Home" left selected from an earlier place).
            CategorySheet(
                mode = if (draft.placing) draft.mode else null,
                selectedIcon = draft.selectedIcon,
                onPickCategory = { key -> draft.pickCategory(key); onLeaveToday() },
                onPickArea = { draft.pickArea(); onLeaveToday() },
            )
        }
    }

    // Circle naming sheet
    val center = draft.pending
    if (draft.showCircleSheet && center != null) {
        // Opens half-height over a light scrim, so the place and its radius circle
        // stay visible while the slider moves; drag up for the rest.
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = {
                val back = draft.fromToday
                draft.dismissCircleSheet()
                if (back) onBackToToday()
            },
            sheetState = sheetState,
            scrimColor = Color.Black.copy(alpha = 0.12f),
        ) {
            CircleEditor(
                initialIcon = draft.selectedIcon,
                initialName = draft.pendingName ?: categoryName(draft.selectedIcon),
                childName = childName,
                radius = draft.pendingRadius,
                onRadiusChange = { draft.pendingRadius = it },
                onSave = { name, radius, trigger, icon, active ->
                    onSaveCircle(name, center.first, center.second, radius, trigger, icon, active)
                    draft.circleSaved()
                },
            )
        }
    }

    // Area naming sheet
    if (draft.showAreaSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { draft.showAreaSheet = false }, sheetState = sheetState) {
            AreaEditor(
                childName = childName,
                area = draft.area,
                mapStyle = mapStyle,
                onSave = { name, trigger, icon, active ->
                    onSaveArea(name, draft.area.map { GeoPoint(it.first, it.second) }, trigger, icon, active)
                    draft.areaSaved()
                },
            )
        }
    }
}

/** How many place types sit side by side in "Add a place". */
private const val TYPE_COLUMNS = 4

/** "Add a place": the place types to drop a pin, then drawing an area instead. */
@Composable
private fun CategorySheet(
    /** What's being placed now (null: nothing, so no choice shows as picked). */
    mode: DrawMode?,
    selectedIcon: String,
    onPickCategory: (String) -> Unit,
    onPickArea: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            str(R.string.p_add_a_place),
            style = OkType.sheetTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        // Place types in the + menu: the same list as the place sheet's icons.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.tourTarget("add.categories")) {
            PlaceIcons.names.chunked(TYPE_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    row.forEach { (key, label) ->
                        TypeTile(
                            label = label,
                            icon = PlaceIcons.forKey(key),
                            selected = mode == DrawMode.PIN && selectedIcon == key,
                            onClick = { onPickCategory(key) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // A short last row keeps its tiles the same width as the rows above.
                    repeat(TYPE_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        OkSoftButton(
            text = str(R.string.pe_draw_an_area_instead),
            onClick = onPickArea,
            modifier = Modifier.tourTarget("add.area"),
        )
    }
}

/** One place type: its icon over its name. */
@Composable
private fun TypeTile(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OkChoiceTile(selected = selected, onClick = onClick, modifier = modifier.heightIn(min = 84.dp)) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) AppTheme.colors.accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp),
        )
        Text(
            label,
            style = OkType.small,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/**
 * Shown only while adding a place: what to tap, an address search as another way
 * to pick the spot, and Cancel to go back to just looking at the map.
 */
@Composable
internal fun PlacingBanner(
    text: String,
    showSearch: Boolean,
    near: Pair<Double, Double>?,
    onPick: (AddressHit) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AddressHit>?>(null) }
    var searching by remember { mutableStateOf(false) }
    fun search() {
        if (query.isBlank()) return
        searching = true
        scope.launch {
            results = searchAddress(context, query, near)
            searching = false
        }
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppTheme.colors.card,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
    ) {
        Column(modifier = Modifier.padding(start = Spacing.md, end = 4.dp, top = 4.dp, bottom = Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text(str(R.string.p_cancel)) }
            }
            if (showSearch) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = Spacing.sm)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; results = null },
                        singleLine = true,
                        label = { Text(str(R.string.p_or_search_an_address)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                        trailingIcon = {
                            IconButton(onClick = { search() }, enabled = query.isNotBlank() && !searching) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = str(R.string.p_search))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val found = results
                when {
                    searching -> Text(
                        str(R.string.p_searching),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                    found != null && found.isEmpty() -> Text(
                        str(R.string.p_no_matches_try_a_street_and_city),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.sm, end = Spacing.sm),
                    )
                    found != null -> Column(modifier = Modifier.padding(top = 4.dp, end = Spacing.sm)) {
                        found.forEach { hit ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { results = null; onPick(hit) },
                            ) {
                                Icon(
                                    Icons.Filled.Place,
                                    contentDescription = null,
                                    tint = AppTheme.colors.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    hit.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = Spacing.sm),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
