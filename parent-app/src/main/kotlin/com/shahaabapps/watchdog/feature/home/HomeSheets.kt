package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType

/** The tile for every child at once, in a sheet's "who" row. */
internal const val EVERYONE = "*"

/** Who a sheet's button will act on, in its own words: "Leo", "everyone". */
internal fun whoLabel(choice: String, kids: List<HomeKid>): String =
    if (choice == EVERYONE) "everyone" else kids.firstOrNull { it.key == choice }?.name.orEmpty()

/**
 * Ring: who, a message, and one button that says what it will do ("Ring Leo").
 * With one child the "who" step is skipped.
 */
@Composable
internal fun RingSheet(kids: List<HomeKid>, onDismiss: () -> Unit, onRing: (keys: Set<String>, message: String) -> Unit) {
    var choice by rememberSaveable { mutableStateOf(kids.first().key) }
    var message by rememberSaveable { mutableStateOf("") }
    OkSheet("Ring a phone", onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, choice, everyone = true) { choice = it }
            Spacer(Modifier.height(16.dp))
        }
        Text(
            "It rings loudly, even on silent. They stop it with a volume or power button.",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        Text(
            "Add a message, if you like",
            style = OkType.label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        RING_MESSAGES.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { text ->
                    ReadyMessage(text, chosen = message == text, modifier = Modifier.weight(1f)) {
                        message = if (message == text) "" else text
                    }
                }
            }
        }
        CupertinoTextField(value = message, onValueChange = { message = it }, placeholder = "Or write your own")
        Spacer(Modifier.height(16.dp))
        OkButton(
            "Ring ${whoLabel(choice, kids)}",
            icon = OkIcons.Bell,
            onClick = { onRing(if (choice == EVERYONE) kids.map { it.key }.toSet() else setOf(choice), message.trim()) },
        )
    }
}

/**
 * See a screen: who, what it does, and one button ("See Leo's screen"). The
 * picture shows on that child's page when their phone has sent it.
 */
@Composable
internal fun SeeScreenSheet(kids: List<HomeKid>, onDismiss: () -> Unit, onSee: (key: String) -> Unit) {
    var choice by rememberSaveable { mutableStateOf(kids.first().key) }
    val name = whoLabel(choice, kids)
    OkSheet("See a screen", onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, choice, everyone = false) { choice = it }
            Spacer(Modifier.height(16.dp))
        }
        Text(
            "You see what is on the phone right now. $name knows you can do this.",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        OkButton("See $name's screen", icon = OkIcons.Screen, onClick = { onSee(choice) })
    }
}

/**
 * Faces to choose from, in equal tiles: up to four side by side, more wrap three
 * to a row. "Everyone" comes last, drawn as the children's faces overlapping.
 */
@Composable
internal fun WhoRow(kids: List<HomeKid>, choice: String, everyone: Boolean, onChoose: (String) -> Unit) {
    val tiles = kids + (if (everyone) listOf<HomeKid?>(null) else emptyList())
    val perRow = if (tiles.size <= WHO_ROW_MAX) tiles.size else PER_ROW
    val face = if (perRow > PER_ROW) 44.dp else 56.dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kid ->
                    val key = kid?.key ?: EVERYONE
                    WhoTile(selected = choice == key, onClick = { onChoose(key) }, modifier = Modifier.weight(1f)) {
                        if (kid != null) ChildFace(kid.name, kid.key, size = face) else FacesTogether(kids, face)
                        Text(
                            kid?.name ?: "Everyone",
                            style = OkType.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One person to choose: soft grey, and pale blue with a blue edge when chosen. */
@Composable
private fun WhoTile(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(WHO_TILE_HEIGHT)
            .clip(shape)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.soft)
            .then(if (selected) Modifier.border(2.dp, AppTheme.colors.primary, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp),
    ) { content() }
}

/** "Everyone": the first two children's faces, the second half over the first. */
@Composable
private fun FacesTogether(kids: List<HomeKid>, face: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(-face / 3)) {
        kids.take(2).forEach { ChildFace(it.name, it.key, size = face) }
    }
}

/** A ready-made message for Ring: tap to use it, tap again to take it back. */
@Composable
private fun ReadyMessage(text: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(if (chosen) AppTheme.colors.selected else AppTheme.colors.card)
            .border(if (chosen) 2.dp else 1.dp, if (chosen) AppTheme.colors.primary else AppTheme.colors.separator, shape)
            .selectable(selected = chosen, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 8.dp),
    ) {
        Text(text, style = OkType.label.copy(fontSize = 14.sp), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** What Ring offers to say in one tap. */
internal val RING_MESSAGES = listOf("Where are you?", "Call me, please", "Dinner is ready", "Come home, please")

private const val WHO_ROW_MAX = 4
private val WHO_TILE_HEIGHT = 112.dp
private const val PER_ROW = 3
