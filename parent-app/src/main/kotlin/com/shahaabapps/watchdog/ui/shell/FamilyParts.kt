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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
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

/** A parent on the Family page: "You", or their email, and whose parent they are. */
internal data class ParentLine(val title: String, val line: String, val open: (() -> Unit)?)

internal class FamilyActions(
    val onOpen: (String) -> Unit,
    val onAdd: () -> Unit,
    val onTour: () -> Unit,
    val onSettings: () -> Unit,
)

private const val PER_ROW = 3

/** Family: a card for each child's phone, "Add a child", then the tour and Settings. */
@Composable
internal fun FamilyList(cards: List<FamilyCard>, parents: List<ParentLine>, actions: FamilyActions) {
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
                str(R.string.p_family),
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            ShowMeHowButton(FeatureGuides.CHILDREN, from = "manage")
        }
        FamilyHeading(str(R.string.p_children))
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
            str(R.string.p_okiddo_kids_reinstalled_on_a),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
        )
        if (parents.isNotEmpty()) {
            FamilyHeading(str(R.string.p_parents))
            FamilyGroup {
                parents.forEach { p ->
                    if (p.open != null) FamilyRow(OkIcons.User, p.title, p.line, p.open) else ShareRow(OkIcons.User, p.title, p.line)
                }
            }
            Text(str(R.string.family_parents_note), style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
        FamilyGroup {
            FamilyRow(OkIcons.Tour, str(R.string.p_show_me_how_it_works), str(R.string.p_a_short_tour_on_the_real_screens), actions.onTour)
            FamilyRow(OkIcons.Settings, str(R.string.p_settings), str(R.string.p_appearance_map_style_account), actions.onSettings)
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
            .clickable(role = Role.Button, onClickLabel = str(R.string.p_open_x_2, card.name), onClick = onClick)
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
            str(R.string.p_add_a_child),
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
        OkRoundButton(OkIcons.Back, str(R.string.p_back), onBack)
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
            FamilyRow(OkIcons.Picture, str(R.string.p_picture), pictureLine(state.hasPhoto), actions.onPicture)
            FamilyRow(OkIcons.Edit, str(R.string.p_rename), str(
                R.string.p_changes_the_name_in_both_apps,
            ), actions.onRename, Modifier.tour("menu.rename"))
            FamilyRow(OkIcons.Users, str(R.string.p_parents), str(
                R.string.p_who_else_looks_after_x,
                state.name,
            ), actions.onParents, Modifier.tour("menu.parents"))
            FamilyRow(OkIcons.Code, str(R.string.p_check_the_connection), str(R.string.p_make_sure_nobody_is_in_between), actions.onVerify)
        }
        FamilyHeading(if (state.mergedInto != null) state.device else str(R.string.p_this_phone))
        FamilyGroup {
            if (state.restoreWaiting) {
                FamilyRow(
                    OkIcons.Clock, str(R.string.p_restore_waiting), str(R.string.p_tap_to_stop_it), actions.onCancelRestore,
                    Modifier.tourTarget("manage.restoreWaiting"), danger = true,
                )
            }
            FamilyRow(
                OkIcons.Sync, str(R.string.p_bring_rules_back), str(R.string.p_after_a_reset_or_a_reinstall_scan), actions.onRestoreScan,
                Modifier.tour("menu.restoreScan"),
            )
            FamilyRow(
                OkIcons.Picture, str(
                    R.string.p_bring_rules_back_from_a_screenshot,
                ), str(R.string.p_choose_a_photo_of_the_code), actions.onRestoreGallery,
                Modifier.tour("menu.restoreGallery"),
            )
            if (state.mergedInto != null) {
                FamilyRow(OkIcons.Phones, str(
                    R.string.p_separate_from_x,
                    state.mergedInto,
                ), str(R.string.p_shows_as_its_own_child_again), actions.onSeparate)
            } else if (state.canMerge) {
                FamilyRow(
                    OkIcons.Merge, str(R.string.p_join_with_another_device), str(R.string.p_one_child_the_same_rules), actions.onMerge,
                    Modifier.tourTarget("manage.merge"),
                )
            }
            if (state.mergedInto == null) {
                FamilyRow(OkIcons.Plus, str(R.string.p_add_another_device), str(
                    R.string.p_a_second_phone_or_a_tablet_for_x,
                    state.name,
                ), actions.onAddDevice)
            }
        }
        FamilyGroup(Modifier.tour("menu.remove")) {
            FamilyRow(
                OkIcons.Trash, str(R.string.p_remove_x_2, state.name), str(R.string.p_unlinks_your_account_from_this), onRemove,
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
        OkRoundButton(OkIcons.Back, str(R.string.p_back), onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChildFace(state.name, state.key, size = 76.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(
                    state.name,
                    style = OkType.sheetTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(str(R.string.family_x_devices, state.devices.size), style = OkType.small, color = AppTheme.colors.secondaryLabel)
            }
        }
        FamilyHeading(str(R.string.p_devices))
        FamilyGroup {
            state.devices.forEach { device ->
                FamilyRow(OkIcons.Phone, device.label, device.line, { onOpenDevice(device.id) })
            }
            FamilyRow(OkIcons.Plus, str(R.string.p_add_another_device), str(R.string.p_a_phone_or_a_tablet_for_x, state.name), onAddDevice)
        }
        FamilyHeading(str(R.string.p_what_they_share))
        FamilyGroup {
            ShareRow(OkIcons.Grid, str(R.string.p_the_same_rules_on_every_device), str(R.string.p_change_one_and_the_others_follow))
            ShareRow(OkIcons.Clock, str(R.string.p_each_device_counts_its_own_time), str(R.string.p_t_1_hour_means_1_hour_on_each))
            ShareRow(OkIcons.Moon, str(R.string.p_bedtime_school_and_close_apps), str(R.string.p_they_cover_every_device))
            ShareRow(OkIcons.Route, str(R.string.p_each_has_its_own_place_and_battery), str(
                R.string.p_pick_the_device_on_x_s_page,
                state.name,
            ))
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
