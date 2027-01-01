package com.shahaabapps.watchdog.feature.find

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.MapPlacesAsk
import com.shahaabapps.watchdog.feature.home.tileFill
import com.shahaabapps.watchdog.feature.home.tileInk
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.ui.IconEmpty

private const val MAX_FOUND = 9
private val FIELD_TEXT = OkType.body.copy(fontSize = 17.sp)
private val LIST_SHAPE = RoundedCornerShape(26.dp)

/**
 * "Find anything": type a word, or pick from what is often looked for, and go
 * straight to the page. Things about a child are for the child picked in the row
 * under the field, which starts on [selectedChildId], the child the Menu was opened for.
 * Part of an app's name finds that app on each device that has it.
 */
@Composable
internal fun FindScreen(
    children: List<ChildChoice>,
    selectedChildId: String,
    onBack: () -> Unit,
    onOpen: (FindTarget, ChildChoice) -> Unit,
    /** Whether a child's apps are closed right now, by their key: closing then reads as opening them again. */
    appsClosed: (key: String) -> Boolean = { false },
    /** What a child's one device said it is, by their key: "Ring the tablet". */
    kindOf: (key: String) -> DeviceKind? = { null },
    viewModel: FindViewModel = hiltViewModel(),
) {
    val shown = children.firstOrNull { it.id == selectedChildId } ?: children.firstOrNull() ?: return
    var query by rememberSaveable { mutableStateOf("") }
    var chosenKey by rememberSaveable { mutableStateOf(shown.key) }
    val child = children.firstOrNull { it.key == chosenKey } ?: shown
    val closed = appsClosed(child.key)
    val open: (FindTarget) -> Unit = { onOpen(it, child) }
    val openItem: (FindItem) -> Unit = { item ->
        // "Places" is the Map on its list of saved places: asked for just before the Map opens.
        if (item.places) MapPlacesAsk.ask(child.id)
        open(item.target)
    }
    val kind = kindOf(child.key)
    val items = remember(child.name, closed, kind) { findItems(child.name, closed, kind) }
    val found = remember(query, items) { hunt(query, items).take(MAX_FOUND) }
    val phones by viewModel.phones.collectAsStateWithLifecycle()
    val apps = remember(query, phones) { huntApps(query, phones.orEmpty()) }
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).imePadding()) {
        GuardianHeader(title = str(R.string.find_anything), onBack = onBack)
        val list = rememberLazyListState()
        KeyboardGoesOnDrag(list)
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // The keyboard's Search key opens what was found first: a page, else an app.
            val openFirst = {
                val first = found.firstOrNull()
                val app = apps.firstOrNull()
                when {
                    // Nothing typed: nothing was looked for, so nothing opens.
                    query.isBlank() -> Unit
                    first != null -> openItem(first)
                    app != null -> open(FindTarget.Page(appRoute(app)))
                    else -> Unit
                }
            }
            item(key = "field") { FindField(query, onSearch = openFirst) { query = it } }
            // The design shows whose page this is for a family of one child too: their one pill, picked.
            item(key = "who") { WhoChips(children, child.key) { chosenKey = it } }
            if (query.isBlank()) {
                item(key = "now-title") { Heading(str(R.string.py_do_it_now)) }
                item(key = "now") { NowTiles(remember(child.name, closed, kind) { findNow(child.name, closed, kind) }, open) }
                item(key = "often-title") { Heading(str(R.string.find_often)) }
                item(key = "often") { FoundCard(items.filter { it.often }, openItem) }
            } else {
                foundItems(found, apps, appsLoaded = phones != null, onItem = openItem, onOpen = open)
            }
        }
    }
}

/** "For which child": a pill for each, their face and name, the one everything here is for filled in. */
@Composable
private fun WhoChips(children: List<ChildChoice>, chosenKey: String, onChoose: (String) -> Unit) {
    val label = str(R.string.p_which_child)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .semantics { contentDescription = label },
    ) {
        children.forEach { child ->
            val on = child.key == chosenKey
            // The chosen pill is filled with that child's own colour, at its strongest: white words read on it.
            val fill = childColorOf(child.key).ink(dark = false)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (on) fill else AppTheme.colors.card)
                    .then(if (on) Modifier else Modifier.border(1.5.dp, AppTheme.colors.strongLine, CircleShape))
                    .selectable(selected = on, role = Role.Tab) { onChoose(child.key) }
                    .padding(start = 5.dp, end = 16.dp),
            ) {
                ChildFace(child.name, child.key, size = 38.dp)
                Text(
                    child.name,
                    style = OkType.label.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** What was found: the pages, then the apps. "Nothing" waits for the apps, which may still hold the answer. */
private fun LazyListScope.foundItems(
    found: List<FindItem>,
    apps: List<FoundApp>,
    appsLoaded: Boolean,
    onItem: (FindItem) -> Unit,
    onOpen: (FindTarget) -> Unit,
) {
    if (found.isEmpty() && apps.isEmpty()) {
        if (appsLoaded) item(key = "none") { NothingFound(onOpen) }
        return
    }
    if (found.isNotEmpty()) item(key = "found") { FoundCard(found, onItem) }
    if (apps.isNotEmpty()) {
        item(key = "apps-title") { Heading(str(R.string.p_apps)) }
        item(key = "apps") { AppsCard(apps, onOpen) }
    }
}

@Composable
private fun NothingFound(onOpen: (FindTarget) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        IconEmpty(OkIcons.Stars, str(R.string.find_nothing), str(R.string.find_try_one_word))
        OkSoftButton(str(R.string.find_open_the_guide), onClick = { onOpen(FindTarget.Page("guide")) })
    }
}

/** "Do it now": two tiles a row, each a picture over a few words. */
@Composable
private fun NowTiles(tiles: List<FindNow>, onOpen: (FindTarget) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                pair.forEach { tile -> NowTile(tile, Modifier.weight(1f).fillMaxHeight()) { onOpen(tile.target) } }
                // An odd one keeps its half of the row.
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NowTile(tile: FindNow, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .heightIn(min = 92.dp)
            .clip(shape)
            .background(AppTheme.colors.card)
            .border(1.5.dp, AppTheme.colors.strongLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Icon(tile.icon, contentDescription = null, tint = colorOf(tile.icon).tileInk(AppTheme.colors.dark), modifier = Modifier.size(32.dp))
        Text(
            tile.title,
            style = OkType.label.copy(fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** The colour a picture is drawn in, by what it shows: the screen green, night violet, a bell or a place coral, the rest blue. */
private fun colorOf(icon: ImageVector): ChildColor = when (icon) {
    OkIcons.Camera -> ChildColor.GREEN
    OkIcons.Moon, OkIcons.Popup -> ChildColor.VIOLET
    OkIcons.Sun, OkIcons.Tour, OkIcons.Stars -> ChildColor.YELLOW
    OkIcons.Bell, OkIcons.Siren, OkIcons.Pin -> ChildColor.CORAL
    else -> ChildColor.BLUE
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

/** Dragging the list is looking through it: the keyboard steps aside, the word typed stays. */
@Composable
private fun KeyboardGoesOnDrag(list: LazyListState) {
    val dragged by list.interactionSource.collectIsDraggedAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(dragged) { if (dragged) keyboard?.hide() }
}

/**
 * The page is opened by tapping what looks like this field, so it is ready to type in at once.
 * Only the first time: coming back from something found leaves the keyboard down.
 */
@Composable
private fun FindField(value: String, onSearch: () -> Unit, onChange: (String) -> Unit) {
    val label = str(R.string.find_anything)
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    var ready by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!ready) runCatching { focus.requestFocus() }
        ready = true
    }
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(AppTheme.colors.card)
            // A blue edge while it is being typed in.
            .then(if (focused) Modifier.border(2.dp, AppTheme.colors.chosen, shape) else Modifier)
            .padding(horizontal = 16.dp),
    ) {
        Icon(OkIcons.Search, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            if (value.isEmpty()) {
                Text(str(R.string.find_what_do_you_want), style = FIELD_TEXT, color = AppTheme.colors.secondaryLabel)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = FIELD_TEXT.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Start),
                cursorBrush = SolidColor(AppTheme.colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = label },
            )
        }
    }
}

@Composable
private fun FoundCard(items: List<FindItem>, onOpen: (FindItem) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(LIST_SHAPE).background(AppTheme.colors.card)) {
        items.forEachIndexed { i, item ->
            FoundRow(item.title, item.detail, last = i == items.lastIndex, onClick = { onOpen(item) }) {
                val color = colorOf(item.icon)
                val dark = AppTheme.colors.dark
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(color.tileFill(dark)),
                ) {
                    Icon(item.icon, contentDescription = null, tint = color.tileInk(dark), modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/** "Leo's phone", or "Leo · Pixel 7a" when the child has more than one device: each counts its own time. */
private fun whereLine(app: FoundApp): String =
    if (app.device.isEmpty()) str(R.string.find_x_s_phone, app.kidName) else str(R.string.pn_find_child_device, app.kidName, app.device)

/** The same route a blocked-app alert opens: that device's Apps list, on this app's rule page. */
private fun appRoute(app: FoundApp): String = "screentime/${app.phoneId}?app=${Uri.encode(app.packageName)}"

/** The apps found by name. A tap opens that app's rule page on that device's Apps list. */
@Composable
private fun AppsCard(apps: List<FoundApp>, onOpen: (FindTarget) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(LIST_SHAPE).background(AppTheme.colors.card)) {
        apps.forEachIndexed { i, app ->
            FoundRow(
                title = app.label,
                detail = whereLine(app),
                last = i == apps.lastIndex,
                onClick = { onOpen(FindTarget.Page(appRoute(app))) },
            ) {
                AppIcon(app.icon, app.label)
            }
        }
    }
}

/** One found row: a picture, two lines and an arrow, with a line under it unless it is the [last]. */
@Composable
private fun FoundRow(title: String, detail: String, last: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        picture()
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp), color = MaterialTheme.colorScheme.onSurface)
            Text(
                detail,
                style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
    }
    if (!last) {
        Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator.copy(alpha = 0.6f)))
    }
}
