package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

/** One phone on the Family page. [phone] is its own label when the child has several. */
internal data class FamilyCard(
    val id: String,
    val key: String,
    val name: String,
    val phone: String?,
    val online: Boolean,
    val restoreWaiting: Boolean,
)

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
        // Cards three to a row, with "Add a child" as the last one.
        val slots: List<FamilyCard?> = cards + null
        slots.chunked(PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { card ->
                    if (card == null) {
                        AddChildCard(actions.onAdd, Modifier.weight(1f).tourTarget("manage.add"))
                    } else {
                        val first = card.id == cards.first().id
                        ChildPhoneCard(
                            card,
                            onClick = { actions.onOpen(card.id) },
                            modifier = Modifier.weight(1f).then(if (first) Modifier.tourTarget("manage.card") else Modifier),
                        )
                    }
                }
                repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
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
        Text(
            card.name,
            style = OkType.label,
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            familyCardLine(card.phone, card.online, card.restoreWaiting),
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
        FamilyHeading("This phone")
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
                    OkIcons.Merge, "Merge with another phone", "Time adds up across both", actions.onMerge,
                    Modifier.tourTarget("manage.merge"),
                )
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

/** The second line on a child's coloured card: dark enough to read on every tint. */
private val CARD_SECOND = Color(0xFF46526B)
