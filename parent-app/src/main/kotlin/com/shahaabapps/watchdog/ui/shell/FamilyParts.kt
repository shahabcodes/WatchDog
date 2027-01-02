package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.GrownUpCharacter
import com.shahaabapps.core.ui.components.GrownUpFigure
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.DeviceStageCard
import com.shahaabapps.watchdog.feature.kids.StageFace
import com.shahaabapps.watchdog.feature.kids.StageRow
import com.shahaabapps.watchdog.feature.kids.StageTile
import com.shahaabapps.watchdog.feature.kids.deviceIcon
import com.shahaabapps.watchdog.feature.kids.deviceUnderline
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.feature.kids.isLongName
import com.shahaabapps.watchdog.feature.kids.tilesPerRow

/** One child on the Family page, however many devices they have. */
internal data class FamilyCard(
    val key: String,
    val name: String,
    /** "Pixel 7a", "2 devices", "Restore waiting". */
    val line: String,
)

/** One of a child's devices on their Family page: its own name, and whether it is reachable with its battery. */
internal data class DeviceLine(
    val id: String,
    val label: String,
    val line: String,
    val online: Boolean,
    /** What the device said it is; null when it has not said (drawn as a phone). */
    val kind: DeviceKind? = null,
    /** A restore waits for the other parents: [line] says so and is shown in place of the kind. */
    val waiting: Boolean = false,
)

/**
 * A parent on the Family page: "You", or their email, and whose parent they are. [character] is the
 * grown-up they are drawn as: nobody chooses it, it follows from their account (see [parentCharacters]).
 */
internal data class ParentLine(
    val title: String,
    val line: String,
    val open: (() -> Unit)?,
    val character: GrownUpCharacter = GrownUpCharacter.NADIA,
    /** Their account's email; blank while it is not known. */
    val email: String = "",
    /** The photo this parent chose for themselves, shown in place of the character; null for none. */
    val photoUrl: String? = null,
)

internal class FamilyActions(
    val onOpen: (String) -> Unit,
    val onAdd: () -> Unit,
    val onTour: () -> Unit,
    val onSettings: () -> Unit,
    val onWidgets: () -> Unit,
    /** Opens the chapter guide; null where the shell gives no way to it, and then the row is left out. */
    val onGuide: (() -> Unit)? = null,
)

private const val PER_ROW = 3

/** Family: a card for each child, "Add a child", the parents, then the tour, Settings, widgets and the guide. */
@Composable
internal fun FamilyList(
    cards: List<FamilyCard>,
    parents: List<ParentLine>,
    actions: FamilyActions,
    /** The parents whose removal waits on a child's phone, by email. */
    removals: List<String> = emptyList(),
    /** The small line at the foot: who looks after whom. */
    foot: String = str(R.string.py_tap_a_child_to_open_their_page),
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .pageWash(AppTheme.colors.wash)
            // The status bar first: what scrolls is cut off under it, not drawn over the clock.
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = LocalBottomBarInset.current + 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 50.dp)) {
            Text(
                str(R.string.p_family),
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        FamilyHeading(str(R.string.p_children))
        // One card for each child, up to three to a row, with "Add a child" as the last one. Every row is full.
        val slots: List<FamilyCard?> = cards + null
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            fullRows(slots, tilesPerRow(cards.map { it.name }, PER_ROW)).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { card ->
                        if (card == null) {
                            AddChildCard(actions.onAdd, Modifier.weight(1f).fillMaxHeight().tourTarget("manage.add"))
                        } else {
                            val first = card.key == cards.first().key
                            ChildPhoneCard(
                                card,
                                onClick = { actions.onOpen(card.key) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .then(if (first) Modifier.tourTarget("manage.card") else Modifier),
                            )
                        }
                    }
                }
            }
        }
        if (parents.isNotEmpty()) {
            FamilyHeading(str(R.string.p_parents))
            val perRow = if (parents.size == 2) 2 else PER_ROW
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                fullRows(parents.withIndex().toList(), perRow).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEach { (_, parent) -> ParentCard(parent, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
        }
        // A removal still waiting for the child's yes. It is only said here: the wait ends on the child's phone.
        removals.forEach { who -> RemovalWaitingNote(who, parents.firstOrNull { it.email == who }?.character) }
        FamilyGroup {
            FamilyRow(OkIcons.Tour, str(R.string.p_show_me_how_it_works), str(R.string.p_a_short_tour_on_the_real_screens), actions.onTour)
            FamilyRow(OkIcons.Settings, str(R.string.p_settings), str(R.string.px_language_text_size_account), actions.onSettings)
            FamilyRow(OkIcons.Widget, str(R.string.py_widgets), str(R.string.py_asks_map_and_new_apps), actions.onWidgets)
            actions.onGuide?.let {
                FamilyRow(OkIcons.Book, str(R.string.px_guide), str(R.string.px_every_screen_in_short_chapters), it)
            }
        }
        if (cards.isNotEmpty()) FamilyNote(foot)
    }
}

/** The pale blue at the top of a page, fading out over [height]. It stays put while the page scrolls. */
internal fun Modifier.pageWash(wash: Color, height: Dp = PAGE_WASH): Modifier = drawBehind {
    val end = height.toPx()
    drawRect(Brush.verticalGradient(listOf(wash, wash.copy(alpha = 0f)), endY = end), size = Size(size.width, end))
}

/**
 * A page under a header whose [bottom] buttons sit at the foot of the screen while the rest is short,
 * and follow it once the page is long enough to scroll.
 */
@Composable
internal fun PinnedPage(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    bottomInset: Dp = 24.dp,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomInset),
        ) {
            Column(
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                content = bottom,
            )
        }
    }
}

/** A section's name on the page itself, over its cards. */
@Composable
private fun FamilyHeading(text: String) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 20.sp, lineHeight = 25.sp),
        fontWeight = OkWeight.Title,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.heightIn(min = 42.dp).wrapContentHeight().semantics { heading() },
    )
}

/** "Removing … waits for a yes on a child's phone, up to 24 hours." */
@Composable
private fun RemovalWaitingNote(who: String, character: GrownUpCharacter?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Their own face, as on their card; a clock while the parents are still being read.
        if (character != null) {
            ParentFace(character)
        } else {
            Icon(OkIcons.Clock, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
        }
        Text(
            str(R.string.pu_removing_x_waits_for_a_yes, who, REMOVAL_WAIT_HOURS.toString()),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A small centred line under the page's cards. */
@Composable
private fun FamilyNote(text: String) {
    Text(
        text,
        style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A child on Family: their character standing on a card in their colour, a little above its top edge. */
@Composable
private fun ChildPhoneCard(card: FamilyCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val color = childColorOf(card.key)
    val photo = LocalChildPhotos.current[card.key] != null
    Box(
        modifier = modifier
            .padding(top = FIGURE_ABOVE)
            .clickable(role = Role.Button, onClickLabel = str(R.string.p_open_x_2, card.name), onClick = onClick)
            .heightIn(min = CARD_HEIGHT),
    ) {
        Box(Modifier.matchParentSize().clip(Shapes.listCard).background(color.brush(dark)))
        ChildFigure(
            card.key,
            width = FIGURE_WIDTH,
            modifier = Modifier
                .align(Alignment.TopCenter)
                // A set height, so the row is not sized by the artwork's own pixels; the figure may be wider than its card.
                .height(FIGURE_WIDTH)
                .wrapContentSize(Alignment.TopCenter, unbounded = true)
                // A character stands a little above the card; a photo sits inside it.
                .offset(y = if (photo) PHOTO_DROP else -FIGURE_ABOVE),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 12.dp),
        ) {
            // A name is never cut: a long one is set smaller and may take a second line.
            Text(
                card.name,
                style = if (isLongName(card.name)) CARD_NAME.copy(fontSize = 14.5.sp, lineHeight = 17.sp) else CARD_NAME,
                color = if (dark) Color.White else CARD_INK,
                textAlign = TextAlign.Center,
            )
            Text(
                card.line,
                style = CARD_LINE,
                color = if (dark) CARD_SECOND_DARK else CARD_SECOND,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AddChildCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(top = FIGURE_ABOVE)
            .clip(Shapes.listCard)
            .border(2.dp, AppTheme.colors.strongLine, Shapes.listCard)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = CARD_HEIGHT),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 28.dp)
                .size(54.dp)
                .clip(CircleShape)
                .background(AppTheme.colors.accent),
        ) {
            Icon(OkIcons.Plus, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Text(
            str(R.string.p_add_a_child),
            style = CARD_NAME,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, bottom = 12.dp),
        )
    }
}

/**
 * A parent on Family: their grown-up character standing on a card in that character's colour, as a
 * child stands on theirs. One that can be opened is a button.
 */
@Composable
private fun ParentCard(parent: ParentLine, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val tint = PARENT_TINTS[parent.character.ordinal % PARENT_TINTS.size]
    Box(
        modifier = modifier
            .padding(top = FIGURE_ABOVE)
            .then(if (parent.open != null) Modifier.clickable(role = Role.Button, onClick = parent.open) else Modifier)
            .heightIn(min = CARD_HEIGHT),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .clip(Shapes.listCard)
                .background(Brush.verticalGradient(if (dark) listOf(tint.fromDark, tint.toDark) else listOf(tint.from, tint.to))),
        )
        GrownUpFigure(
            width = FIGURE_WIDTH,
            character = parent.character,
            fade = true,
            photoUrl = parent.photoUrl,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .height(FIGURE_WIDTH)
                .wrapContentSize(Alignment.TopCenter, unbounded = true)
                // A character stands a little above the card; a photo sits inside it, as a child's does.
                .offset(y = if (parent.photoUrl != null) PHOTO_DROP else -FIGURE_ABOVE),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 12.dp),
        ) {
            // An email is long for a card: it is set smaller and may break onto a second line.
            val email = '@' in parent.title
            Text(
                parent.title,
                style = if (email) CARD_LINE.copy(fontWeight = OkWeight.Title) else CARD_NAME,
                color = if (dark) Color.White else CARD_INK,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (parent.line.isNotBlank()) {
                Text(
                    parent.line,
                    style = CARD_LINE,
                    color = if (dark) CARD_SECOND_DARK else CARD_SECOND,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * A white card holding [FamilyRow]s, with a hairline between one row and the next.
 * [title] is the section's name inside the card. With [divided] false the card
 * holds other things (chips, a note) and draws no lines.
 */
@Composable
internal fun FamilyGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    divided: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        if (title != null) GroupTitle(title)
        if (divided) DividedRows(content) else content()
    }
}

/** A section's name inside its card. */
@Composable
internal fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 19.sp, lineHeight = 24.sp),
        fontWeight = OkWeight.Title,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(top = 4.dp).heightIn(min = 42.dp).wrapContentHeight().semantics { heading() },
    )
}

/** Rows one under the other, with a hairline between them that starts after the icon. */
@Composable
private fun DividedRows(content: @Composable () -> Unit) {
    val line = AppTheme.colors.separator
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tops = remember { mutableStateOf(emptyList<Int>()) }
    Layout(
        content = content,
        modifier = Modifier.drawBehind {
            val inset = DIVIDER_START.toPx()
            tops.value.drop(1).forEach { y ->
                drawRect(line, topLeft = Offset(if (rtl) 0f else inset, y.toFloat()), size = Size(size.width - inset, 1.dp.toPx()))
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val ys = placeables.runningFold(0) { y, p -> y + p.height }
        tops.value = ys.dropLast(1)
        layout(placeables.maxOfOrNull { it.width } ?: constraints.minWidth, ys.last()) {
            placeables.forEachIndexed { i, p -> p.placeRelative(0, ys[i]) }
        }
    }
}

/** The six tints an icon's square can have: the square, then the icon, in light and in dark. */
@Suppress("MagicNumber")
internal enum class Hue(private val fill: Color, private val ink: Color, private val fillDark: Color, private val inkDark: Color) {
    BLUE(Color(0xFFE3EEFF), Color(0xFF2468EE), Color(0xFF1D3566), Color(0xFF86B4FF)),
    CORAL(Color(0xFFFFE9E3), Color(0xFFE8513B), Color(0xFF4A2A33), Color(0xFFFF9A8A)),
    VIOLET(Color(0xFFECE8FF), Color(0xFF6A54E8), Color(0xFF322F66), Color(0xFFB9ACFF)),
    GREEN(Color(0xFFDBF6EC), Color(0xFF0C8F72), Color(0xFF17443F), Color(0xFF5FD9B6)),
    YELLOW(Color(0xFFFFF0CC), Color(0xFFC77700), Color(0xFF463A1E), Color(0xFFFFC75A)),
    NEUTRAL(Color(0xFFEAEFF6), Color(0xFF5B6780), Color(0xFF27365F), Color(0xFFA9B6D2)),
    ;

    fun fill(dark: Boolean): Color = if (dark) fillDark else fill
    fun ink(dark: Boolean): Color = if (dark) inkDark else ink
}

/** The tint the design gives each icon; blue for any it does not name. */
internal fun hueOf(icon: ImageVector): Hue = when (icon) {
    OkIcons.Picture, OkIcons.Users, OkIcons.Trash, OkIcons.Gift, OkIcons.Bell, OkIcons.Ring, OkIcons.Pin, OkIcons.Leave -> Hue.CORAL
    OkIcons.Widget, OkIcons.Book, OkIcons.Moon, OkIcons.Merge, OkIcons.Grid, OkIcons.Layers, OkIcons.Popup, OkIcons.Mask -> Hue.VIOLET
    OkIcons.Map, OkIcons.Shield, OkIcons.Camera, OkIcons.Screen, OkIcons.Wifi, OkIcons.Battery, OkIcons.Check, OkIcons.Zone -> Hue.GREEN
    OkIcons.Tour, OkIcons.Key, OkIcons.Star, OkIcons.Alert, OkIcons.Usb, OkIcons.Box, OkIcons.Ask -> Hue.YELLOW
    OkIcons.Settings, OkIcons.Log, OkIcons.Pause -> Hue.NEUTRAL
    else -> Hue.BLUE
}

/** A row with a tinted icon, a title, one line under it and an arrow. */
@Composable
internal fun FamilyRow(
    icon: ImageVector,
    title: String,
    line: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp)
            .padding(vertical = 10.dp),
    ) {
        RowWords(icon, title, line, Modifier.weight(1f), danger)
        Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
    }
}

/** The icon on its tinted square, the title and the line under it. */
@Composable
private fun RowWords(icon: ImageVector, title: String, line: String, modifier: Modifier = Modifier, danger: Boolean = false) {
    val dark = AppTheme.colors.dark
    val hue = if (danger) Hue.CORAL else hueOf(icon)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(hue.fill(dark)),
        ) {
            Icon(icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = ROW_TITLE, color = if (danger) AppTheme.colors.destructive else MaterialTheme.colorScheme.onBackground)
            if (line.isNotBlank()) {
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** What one child's page shows about the phone. */
internal data class ChildPageState(
    val name: String,
    val key: String,
    val line: String,
    val hasPhoto: Boolean,
    val mergedInto: String?,
    val canMerge: Boolean,
    val restoreWaiting: Boolean,
    /** The first child, whose rows the guides point at. */
    val first: Boolean,
    /** This device by its own name ("Pixel 7a"), and how it is doing ("Online, 62% battery"). */
    val device: String,
    val deviceLine: String,
    /** Their age in whole years, from the date of birth typed on their phone or set by a parent; null when none was given. */
    val age: Int? = null,
    /** The line under "Date of birth": the date, or that none is set. */
    val birthDate: String = "",
    /** What this device said it is; null when it has not said (drawn as a phone). */
    val deviceKind: DeviceKind? = null,
    /** The line under "Parents": "You and adam@example.com", "Only you". */
    val parents: String = "",
    val about: PageAbout = PageAbout.BOTH,
    /** With several devices, on the child's own page: each of them, a row that opens its page. */
    val devices: List<DeviceLine> = emptyList(),
)

/** What a page under Family is about: a child and their only device, a child who has several, or one of those. */
internal enum class PageAbout { BOTH, CHILD, DEVICE }

internal class ChildPageActions(
    val onPicture: () -> Unit,
    val onRename: () -> Unit,
    val onParents: () -> Unit,
    val onVerify: () -> Unit,
    /** Opens "Bring rules back": the page that scans the code, or shows the wait. */
    val onRestore: () -> Unit,
    val onMerge: () -> Unit,
    val onSeparate: () -> Unit,
    /** Pairs one more device; the app then asks whose it is. */
    val onAddDevice: () -> Unit = {},
    /** Opens the page about this device (battery, permissions); null where the shell gives no way to it. */
    val onPhone: (() -> Unit)? = null,
    /** Opens the computer's screenshot settings; null for a phone, or where the shell gives no way to it. */
    val onDeskShots: (() -> Unit)? = null,
    /** Opens the calendar that sets or corrects the child's date of birth. */
    val onBirthDate: () -> Unit = {},
    /** Opens the page of one of several devices, by its id. */
    val onDevice: (String) -> Unit = {},
    /** Opens the page about what the devices share, where two can be separated. */
    val onDevices: () -> Unit = {},
)

/**
 * A child: picture, name, parents, the connection, then the device itself, restoring, joining and
 * removing. A child with several devices has the same page with every device on it; what is done to one
 * device (the connection, restoring, separating, removing) is on that device's own page.
 */
@Composable
internal fun ChildPage(state: ChildPageState, actions: ChildPageActions, onBack: () -> Unit, onRemove: () -> Unit) {
    val tour = { id: String -> if (state.first) Modifier.tourTarget(id) else Modifier }
    // A full page over Family: no Menu button on it.
    HideMenu()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = if (state.about == PageAbout.DEVICE) state.device else state.name, onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        ) {
            ChildHead(state.name, state.key, childHeadTitle(state.name, state.age), state.line, actions.onPicture)
            if (state.about != PageAbout.DEVICE) ChildRows(state, actions, tour)
            if (state.about == PageAbout.CHILD) DevicesRows(state, actions) else DeviceRows(state, actions, tour)
            if (state.about != PageAbout.CHILD) {
                val what = if (state.about == PageAbout.DEVICE) state.device else state.name
                OkDangerButton(str(R.string.p_remove_x_2, what), onRemove, tour("menu.remove"))
            }
        }
    }
}

/** What belongs to the child, whichever devices they have. */
@Composable
private fun ChildRows(state: ChildPageState, actions: ChildPageActions, tour: (String) -> Modifier) {
    FamilyGroup {
        FamilyRow(OkIcons.Picture, str(R.string.p_picture), pictureLine(state.hasPhoto), actions.onPicture)
        FamilyRow(
            OkIcons.Edit, str(R.string.p_rename), str(R.string.p_changes_the_name_in_both_apps), actions.onRename,
            tour("menu.rename"),
        )
        FamilyRow(OkIcons.Calendar, str(R.string.p_date_of_birth), state.birthDate, actions.onBirthDate)
        FamilyRow(
            OkIcons.Users, str(R.string.p_parents), state.parents, actions.onParents,
            tour("menu.parents"),
        )
        if (state.about == PageAbout.BOTH) ConnectionRow(actions)
    }
}

@Composable
private fun ConnectionRow(actions: ChildPageActions) {
    FamilyRow(
        OkIcons.Code, str(R.string.p_check_the_connection), str(R.string.p_make_sure_nobody_is_in_between), actions.onVerify,
    )
}

@Composable
private fun AddDeviceRow(actions: ChildPageActions) {
    FamilyRow(
        OkIcons.Plus, str(R.string.p_add_another_device), str(R.string.px_a_tablet_or_a_second_phone),
        actions.onAddDevice,
    )
}

/** One device: how it is, bringing its rules back, and joining it to another child or separating it. */
@Composable
private fun DeviceRows(state: ChildPageState, actions: ChildPageActions, tour: (String) -> Modifier) {
    FamilyGroup(title = str(R.string.px_device)) {
        val phone = actions.onPhone
        if (phone != null) {
            FamilyRow(deviceIcon(state.deviceKind), state.device, state.deviceLine, phone)
        } else {
            FamilyFactRow(deviceIcon(state.deviceKind), state.device, state.deviceLine)
        }
        // A computer takes regular screenshots; a parent turns them on or off and sets how often here. Phones do not.
        actions.onDeskShots?.takeIf { state.deviceKind == DeviceKind.COMPUTER }?.let { open ->
            FamilyRow(OkIcons.Camera, str(R.string.ds_row_title), str(R.string.ds_row_line), open)
        }
        if (state.about == PageAbout.DEVICE) ConnectionRow(actions)
        if (state.about == PageAbout.BOTH) AddDeviceRow(actions)
        // One row for bringing rules back: its page scans the code, takes a screenshot of it, and shows a wait.
        FamilyRow(
            OkIcons.Refresh,
            str(R.string.p_bring_rules_back),
            str(if (state.restoreWaiting) R.string.py_waiting_tap_to_see_or_stop_it else R.string.py_after_a_reset_or_a_reinstall),
            actions.onRestore,
            tour("menu.restoreScan")
                .then(tour("menu.restoreGallery"))
                .then(if (state.restoreWaiting) Modifier.tourTarget("manage.restoreWaiting") else Modifier),
            danger = state.restoreWaiting,
        )
        if (state.mergedInto != null) {
            FamilyRow(
                OkIcons.Phones, str(R.string.p_separate_from_x, state.mergedInto), str(R.string.p_shows_as_its_own_child_again),
                actions.onSeparate,
            )
        } else if (state.canMerge) {
            FamilyRow(
                OkIcons.Phones, str(R.string.px_join_a_device_already_linked), str(R.string.px_if_it_shows_as_another_child_now),
                actions.onMerge, Modifier.tourTarget("manage.merge"),
            )
        }
    }
}

/** Every device of a child who has several, then one more, and what the devices share. */
@Composable
private fun DevicesRows(state: ChildPageState, actions: ChildPageActions) {
    FamilyGroup(title = str(R.string.p_devices)) {
        state.devices.forEach { device ->
            FamilyRow(deviceIcon(device.kind), device.label, device.line, { actions.onDevice(device.id) }, danger = device.waiting)
        }
        AddDeviceRow(actions)
        FamilyRow(
            OkIcons.Phones, str(R.string.fd_how_they_work_together), str(R.string.fd_what_they_share_or_separate_them),
            actions.onDevices,
        )
    }
}

/**
 * The top of a child's page: their face with a "+" that opens their picture, [title] ("Leo, 12", or
 * the name alone) and one line about the phone.
 */
@Composable
private fun ChildHead(name: String, key: String, title: String, line: String, onPicture: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val label = str(R.string.p_x_s_picture, name)
        Box(
            // Not cut to the face's circle: the "+" stands out over its edge.
            Modifier
                .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onPicture)
                .semantics { contentDescription = label },
        ) {
            ChildFace(name, key, size = 92.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp)
                    .border(3.dp, AppTheme.colors.groupedBackground, BADGE)
                    .clip(BADGE)
                    .background(AppTheme.colors.accent),
            ) {
                Icon(OkIcons.Plus, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Column {
            Text(
                title,
                style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(line, style = OkType.body, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** What a child with several devices shows on Family: each device, and what the devices share. */
internal class KidPageState(val name: String, val key: String, val devices: List<DeviceLine>)

/**
 * One child with several devices: the devices side by side with the child between them, "Leo has two
 * devices", then what they share. A device opens its own page (connection, bringing rules back, adding
 * a device, separating, removing). [onSeparate] takes the two apart again; it is null when there are
 * more than two, where each device is separated on its own page.
 */
@Composable
internal fun KidPage(state: KidPageState, onBack: () -> Unit, onOpenDevice: (String) -> Unit, onSeparate: (() -> Unit)?) {
    // "Both" reads better than "every" while there are exactly two.
    val two = state.devices.size == 2
    HideMenu()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.p_devices), onBack = onBack)
        PinnedPage(
            bottom = { if (onSeparate != null) OkDangerButton(str(R.string.py_separate_them), onSeparate) },
        ) {
            DeviceStage(state, onOpenDevice)
            val count = state.devices.size
            Text(
                if (two) str(R.string.py_x_has_two_devices, state.name) else str(R.string.py_x_has_x_devices, state.name, count),
                style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { heading() },
            )
            FamilyGroup {
                FamilyFactRow(
                    OkIcons.Rules,
                    str(if (two) R.string.px_the_same_rules_on_both else R.string.p_the_same_rules_on_every_device),
                    str(if (two) R.string.px_change_one_and_the_other_follows else R.string.p_change_one_and_the_others_follow),
                )
                FamilyFactRow(OkIcons.Clock, str(R.string.p_each_device_counts_its_own_time), str(R.string.p_t_1_hour_means_1_hour_on_each))
                FamilyFactRow(
                    OkIcons.Moon, str(R.string.p_bedtime_school_and_close_apps),
                    str(if (two) R.string.px_they_cover_both_devices else R.string.p_they_cover_every_device),
                )
                FamilyFactRow(
                    OkIcons.Map, str(R.string.p_each_has_its_own_place_and_battery),
                    str(R.string.p_pick_the_device_on_x_s_page, state.name),
                )
            }
        }
    }
}

/** The devices on a card in the child's colour, two to a row, with the child's face between the first two. */
@Composable
private fun DeviceStage(state: KidPageState, onOpenDevice: (String) -> Unit) {
    DeviceStageCard(state.key) {
        state.devices.chunked(2).forEachIndexed { index, row ->
            StageRow {
                DeviceTile(row[0], onOpenDevice, Modifier.weight(1f).fillMaxHeight())
                if (index == 0) StageFace(state.name, state.key)
                if (row.size > 1) DeviceTile(row[1], onOpenDevice, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** One device on the stage. Its line is its kind; a restore that waits is said instead. Opens its page. */
@Composable
private fun DeviceTile(device: DeviceLine, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val line = if (device.waiting) device.line else deviceUnderline(device.label, device.kind, unknown = device.line)
    StageTile(device.label, line, device.kind, modifier, onOpen = { onOpen(device.id) })
}

/** A fact about a child's devices: a tinted icon, a title and one line. Nothing to tap. */
@Composable
internal fun FamilyFactRow(icon: ImageVector, title: String, line: String) {
    RowWords(icon, title, line, Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp).wrapContentHeight())
}

/** A grown-up character's colour on Family: the card from top to bottom, in light and in dark. */
internal class ParentTint(val from: Color, val to: Color, val fromDark: Color, val toDark: Color)

/** In the order of [GrownUpCharacter]: the design gives each of the three its own colour. */
internal val PARENT_TINTS = listOf(
    ParentTint(Color(0xFFDDF7F1), Color(0xFFB0E9DB), Color(0xFF10585B), Color(0xFF133E4D)),
    ParentTint(Color(0xFFE3E8FF), Color(0xFFC2CDFF), Color(0xFF253885), Color(0xFF1E2D63)),
    ParentTint(Color(0xFFEFE9FF), Color(0xFFD9CDFF), Color(0xFF4A3D91), Color(0xFF313069)),
)

private val CARD_HEIGHT = 138.dp
private val FIGURE_WIDTH = 118.dp

/** How far a character stands above its card's top edge, and how far below it a photo starts. */
private val FIGURE_ABOVE = 12.dp
private val PHOTO_DROP = 6.dp
private val BADGE = RoundedCornerShape(11.dp)

/** How far down a page its pale blue top fades out. */
private val PAGE_WASH = 230.dp

/** Where the hairline between two rows starts: past the icon's square. */
private val DIVIDER_START = 60.dp

private val ROW_TITLE = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp)
private val CARD_NAME = OkType.childNameSmall.copy(fontSize = 17.5.sp, lineHeight = 20.sp)
private val CARD_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = OkWeight.Mid)
private val CARD_INK = Color(0xFF14213D)

/** The second line on a coloured card: dark enough to read on every tint. */
private val CARD_SECOND = Color(0xFF33415F)
private val CARD_SECOND_DARK = Color(0xFFD6E1F6)
