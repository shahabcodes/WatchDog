package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.feature.kids.isLongName
import com.shahaabapps.watchdog.feature.kids.tilesPerRow

/** One child on the Family page, however many devices they have. */
internal data class FamilyCard(
    val key: String,
    val name: String,
    /** "Online", "2 devices", "Restore waiting". */
    val line: String,
)

/** One of a child's devices on their Family page: its own name, and whether it is reachable with its battery. */
internal data class DeviceLine(val id: String, val label: String, val line: String, val online: Boolean)

internal class FamilyActions(
    val onOpen: (String) -> Unit,
    val onAdd: () -> Unit,
    val onTour: () -> Unit,
    val onSettings: () -> Unit,
)

private const val PER_ROW = 3

/** Family: a card for each child's phone, "Add a child", then the tour and Settings. */
@Composable
internal fun FamilyList(cards: List<FamilyCard>, actions: FamilyActions) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp, bottom = LocalBottomBarInset.current + 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Family",
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            ShowMeHowButton(FeatureGuides.CHILDREN, from = "manage")
        }
        FamilyHeading("Children")
        // One card for each child, up to three to a row, with "Add a child" as the last one. Every row is full.
        val slots: List<FamilyCard?> = cards + null
        fullRows(slots, tilesPerRow(cards.map { it.name }, PER_ROW)).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
        Text(
            "Okiddo Kids reinstalled on a child's phone? Don't add it as a new child: open the child and tap " +
                "\"Bring rules back\". Places, rules and history stay.",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
        )
        FamilyGroup {
            FamilyRow(OkIcons.Tour, "Show me how it works", "A short tour on the real screens", actions.onTour)
            FamilyRow(OkIcons.Settings, "Settings", "Appearance, map style, account", actions.onSettings)
        }
    }
}

@Composable
private fun FamilyHeading(text: String) {
    Text(
        text,
        style = OkType.label,
        fontWeight = OkWeight.Title,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

@Composable
private fun ChildPhoneCard(card: FamilyCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val color = childColorOf(card.key)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .softShadow(8.dp, Shapes.childCardSmall)
            .clip(Shapes.childCardSmall)
            .background(color.brush(dark))
            .clickable(role = Role.Button, onClickLabel = "Open ${card.name}", onClick = onClick)
            .heightIn(min = 138.dp)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        ChildFace(card.name, card.key, size = 78.dp)
        // A name is never cut: a long one is set smaller and may take a second line.
        Text(
            card.name,
            style = if (isLongName(card.name)) OkType.label.copy(fontSize = 13.5.sp, lineHeight = 17.sp) else OkType.label,
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            card.line,
            style = OkType.small,
            color = if (dark) AppTheme.colors.secondaryLabel else CARD_SECOND,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddChildCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(Shapes.childCardSmall)
            .background(AppTheme.colors.card)
            .border(1.5.dp, AppTheme.colors.separator, Shapes.childCardSmall)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 138.dp)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp).clip(CircleShape).background(AppTheme.colors.accent),
        ) {
            Icon(OkIcons.Plus, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Text(
            "Add a child",
            style = OkType.label,
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** A white card holding [FamilyRow]s. */
@Composable
internal fun FamilyGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .softShadow(8.dp, Shapes.tile)
            .clip(Shapes.tile)
            .background(AppTheme.colors.card)
            .padding(vertical = 4.dp),
    ) { content() }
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
    val ink = if (danger) AppTheme.colors.destructive else AppTheme.colors.accent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(ink.copy(alpha = 0.12f)),
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            val titleInk = if (danger) ink else MaterialTheme.colorScheme.onBackground
            Text(title, style = OkType.label, fontWeight = OkWeight.Label, color = titleInk)
            Text(line, style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
        Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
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
    /** What this device is called in the rows about it: "this phone", or its own name when the child has several. */
    val device: String = "phone",
)

internal class ChildPageActions(
    val onPicture: () -> Unit,
    val onRename: () -> Unit,
    val onParents: () -> Unit,
    val onVerify: () -> Unit,
    val onRestoreScan: () -> Unit,
    val onRestoreGallery: () -> Unit,
    val onCancelRestore: () -> Unit,
    val onMerge: () -> Unit,
    val onSeparate: () -> Unit,
    /** Pairs one more device; the app then asks whose it is. */
    val onAddDevice: () -> Unit = {},
)

/** One child's phone: picture, name, parents, the connection, restoring, merging and removing. */
@Composable
internal fun ChildPage(state: ChildPageState, actions: ChildPageActions, onBack: () -> Unit, onRemove: () -> Unit) {
    fun Modifier.tour(id: String) = if (state.first) tourTarget(id) else this
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = LocalBottomBarInset.current + 16.dp),
    ) {
        OkRoundButton(OkIcons.Back, "Back", onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChildFace(state.name, state.key, size = 76.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(
                    state.name,
                    style = OkType.sheetTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(state.line, style = OkType.small, color = AppTheme.colors.secondaryLabel)
            }
        }
        FamilyGroup {
            FamilyRow(OkIcons.Picture, "Picture", pictureLine(state.hasPhoto), actions.onPicture)
            FamilyRow(OkIcons.Edit, "Rename", "Changes the name in both apps", actions.onRename, Modifier.tour("menu.rename"))
            FamilyRow(OkIcons.Users, "Parents", "Who else looks after ${state.name}", actions.onParents, Modifier.tour("menu.parents"))
            FamilyRow(OkIcons.Code, "Check the connection", "Make sure nobody is in between", actions.onVerify)
        }
        FamilyHeading(if (state.mergedInto != null) state.device else "This phone")
        FamilyGroup {
            if (state.restoreWaiting) {
                FamilyRow(
                    OkIcons.Clock, "Restore waiting", "Tap to stop it", actions.onCancelRestore,
                    Modifier.tourTarget("manage.restoreWaiting"), danger = true,
                )
            }
            FamilyRow(
                OkIcons.Sync, "Bring rules back", "After a reset or a reinstall: scan the code", actions.onRestoreScan,
                Modifier.tour("menu.restoreScan"),
            )
            FamilyRow(
                OkIcons.Picture, "Bring rules back from a screenshot", "Choose a photo of the code", actions.onRestoreGallery,
                Modifier.tour("menu.restoreGallery"),
            )
            if (state.mergedInto != null) {
                FamilyRow(OkIcons.Phones, "Separate from ${state.mergedInto}", "Shows as its own child again", actions.onSeparate)
            } else if (state.canMerge) {
                FamilyRow(
                    OkIcons.Merge, "Join with another device", "One child, the same rules", actions.onMerge,
                    Modifier.tourTarget("manage.merge"),
                )
            }
            if (state.mergedInto == null) {
                FamilyRow(OkIcons.Plus, "Add another device", "A second phone or a tablet for ${state.name}", actions.onAddDevice)
            }
        }
        FamilyGroup(Modifier.tour("menu.remove")) {
            FamilyRow(
                OkIcons.Trash, "Remove ${state.name}", "Unlinks your account from this phone", onRemove,
                danger = true,
            )
        }
    }
}

/** What a child with several devices shows on Family: each device, and the way to add one more. */
internal class KidPageState(val name: String, val key: String, val devices: List<DeviceLine>)

/**
 * One child with several devices: each device by its own name with whether it is
 * reachable and its battery, then "Add another device". A device's row opens
 * that device's own page (connection, bringing rules back, separating, removing).
 */
@Composable
internal fun KidPage(state: KidPageState, onBack: () -> Unit, onOpenDevice: (String) -> Unit, onAddDevice: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = LocalBottomBarInset.current + 16.dp),
    ) {
        OkRoundButton(OkIcons.Back, "Back", onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChildFace(state.name, state.key, size = 76.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(
                    state.name,
                    style = OkType.sheetTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text("${state.devices.size} devices", style = OkType.small, color = AppTheme.colors.secondaryLabel)
            }
        }
        FamilyHeading("Devices")
        FamilyGroup {
            state.devices.forEach { device ->
                FamilyRow(OkIcons.Phone, device.label, device.line, { onOpenDevice(device.id) })
            }
            FamilyRow(OkIcons.Plus, "Add another device", "A phone or a tablet for ${state.name}", onAddDevice)
        }
        FamilyHeading("What they share")
        FamilyGroup {
            ShareRow(OkIcons.Grid, "The same rules on every device", "Change one, and the others follow")
            ShareRow(OkIcons.Clock, "Each device counts its own time", "1 hour means 1 hour on each")
            ShareRow(OkIcons.Moon, "Bedtime, school and Close apps", "They cover every device")
            ShareRow(OkIcons.Route, "Each has its own place and battery", "Pick the device on ${state.name}'s page")
        }
    }
}

/** A fact about a child's devices: a tinted icon, a title and one line. Nothing to tap. */
@Composable
private fun ShareRow(icon: ImageVector, title: String, line: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        val ink = AppTheme.colors.accent
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(ink.copy(alpha = 0.12f)),
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = OkType.label, fontWeight = OkWeight.Label, color = MaterialTheme.colorScheme.onBackground)
            Text(line, style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** The second line on a child's coloured card: dark enough to read on every tint. */
private val CARD_SECOND = Color(0xFF46526B)
