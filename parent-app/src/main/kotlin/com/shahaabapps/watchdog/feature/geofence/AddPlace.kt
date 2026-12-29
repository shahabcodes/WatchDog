package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.GeoPoint
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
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
        MapSheet(onDismiss = { draft.showCategorySheet = false }, sheetState = sheetState) {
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
        MapSheet(
            onDismiss = {
                val back = draft.fromToday
                draft.dismissCircleSheet()
                if (back) onBackToToday()
            },
            sheetState = sheetState,
            scrim = Color.Black.copy(alpha = LIGHT_SCRIM),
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
        MapSheet(onDismiss = { draft.showAreaSheet = false }, sheetState = sheetState) {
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

/** The dim behind the new-place sheet: light, so the place and its circle stay in view. */
private const val LIGHT_SCRIM = 0.12f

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
            modifier = Modifier.padding(top = 6.dp).semantics { heading() },
        )
        // Place types in the + menu: the same list as the place sheet's icons.
        Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.tourTarget("add.categories")) {
            PlaceIcons.names.chunked(TYPE_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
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

/** One place type: its icon over its name, on a soft tile (prototype "Add a place"). */
@Composable
private fun TypeTile(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(Shapes.field)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.soft)
            .then(if (selected) Modifier.border(2.dp, AppTheme.colors.accent, Shapes.field) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = 2.dp, end = 2.dp, top = 12.dp, bottom = 10.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) AppTheme.colors.accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp),
        )
        Text(
            label,
            style = OkType.small.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/**
 * Shown only while adding a place (prototype "Draw an area" and the address bar):
 * outlining an [area], what to tap next with Undo and Finish; dropping a pin, an
 * address search as another way to pick the spot. The round x stops adding.
 */
@Composable
internal fun PlacingBanner(
    /** The outline so far, or null while dropping a pin. */
    area: AreaDraft?,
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
    Surface(shape = Shapes.field, color = AppTheme.colors.card, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = if (area != null) 16.dp else 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (area != null) {
                    val closed = area.points >= AREA_MIN_POINTS
                    Text(
                        if (closed) str(R.string.px_tap_finish_when_closed) else str(R.string.px_tap_around_the_edge),
                        style = OkType.body.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (area.points > 0) MapMiniButton(str(R.string.p_undo), area.onUndo, fill = AppTheme.colors.soft)
                    if (closed) {
                        MapMiniButton(
                            str(R.string.px_finish),
                            area.onFinish,
                            fill = AppTheme.colors.primary,
                            ink = AppTheme.colors.onPrimary,
                        )
                    }
                } else {
                    AddressField(
                        query = query,
                        onChange = { query = it; results = null },
                        canSearch = !searching,
                        onSearch = { search() },
                        modifier = Modifier.weight(1f),
                    )
                }
                StopAddingButton(onCancel)
            }
            if (area == null) {
                val found = results
                when {
                    searching -> Text(
                        str(R.string.p_searching),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.sm, start = 8.dp),
                    )
                    found != null && found.isEmpty() -> Text(
                        str(R.string.p_no_matches_try_a_street_and_city),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.sm, start = 8.dp, end = Spacing.sm),
                    )
                    found != null -> Column(modifier = Modifier.padding(top = 4.dp, start = 8.dp, end = Spacing.sm)) {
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

/** An area needs this many corners before it can be finished. */
private const val AREA_MIN_POINTS = 3

/** "Search an address, or tap the map": a soft field, with the arrow that searches once something is typed. */
@Composable
private fun AddressField(
    query: String,
    onChange: (String) -> Unit,
    canSearch: Boolean,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hint = str(R.string.px_search_an_address_or_tap_the_map)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(48.dp).clip(Shapes.field).background(AppTheme.colors.soft).padding(start = 14.dp),
    ) {
        Icon(OkIcons.Search, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = OkType.body.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(AppTheme.colors.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier.weight(1f).padding(start = 10.dp).semantics { contentDescription = hint },
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            hint,
                            style = OkType.body,
                            color = AppTheme.colors.secondaryLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            },
        )
        if (query.isNotBlank()) {
            IconButton(onClick = onSearch, enabled = canSearch) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = str(R.string.p_search), tint = AppTheme.colors.accent)
            }
        }
    }
}

/** The round x at the end of the bar: stops adding. */
@Composable
private fun StopAddingButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(
            OkIcons.Close,
            contentDescription = str(R.string.px_stop_adding),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}
