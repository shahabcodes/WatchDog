package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkChoiceTile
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
        CupertinoTextField(value = message, onValueChange = { message = it }, placeholder = "Message (for example: Call me now)")
        Text(
            "It rings loudly even on silent and shows your message. They can stop it with a volume or power button.",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
        )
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
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        OkButton("See $name's screen", icon = OkIcons.Screen, onClick = { onSee(choice) })
    }
}

/** Faces to choose from, three to a row so every row is full; "Everyone" first when [everyone]. */
@Composable
internal fun WhoRow(kids: List<HomeKid>, choice: String, everyone: Boolean, onChoose: (String) -> Unit) {
    val tiles = (if (everyone) listOf<HomeKid?>(null) else emptyList()) + kids
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kid ->
                    val key = kid?.key ?: EVERYONE
                    OkChoiceTile(selected = choice == key, onClick = { onChoose(key) }, modifier = Modifier.weight(1f)) {
                        if (kid != null) {
                            ChildFace(kid.name, kid.key, size = 48.dp)
                        } else {
                            Icon(OkIcons.Users, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.height(48.dp))
                        }
                        Text(
                            kid?.name ?: "Everyone",
                            style = OkType.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private const val PER_ROW = 3
