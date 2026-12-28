package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import com.shahaabapps.watchdog.feature.usage.RuleChip
import java.time.ZonedDateTime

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

/** How long Close apps can last. */
internal enum class CloseFor(val label: String, val minutes: Int) {
    HALF_HOUR("30 min", HOUR_MINUTES / 2),
    HOUR("1 hour", HOUR_MINUTES),
    TWO_HOURS("2 hours", 2 * HOUR_MINUTES),
    MORNING("Until morning", 0),
}

/** The hour "Until morning" ends at. */
private const val MORNING_HOUR = 7

/** When a Close apps pressed at [now] ends: so many minutes on, or the next 7:00 in the morning. */
internal fun closeUntil(choice: CloseFor, now: ZonedDateTime): Long {
    val until = if (choice == CloseFor.MORNING) {
        val morning = now.toLocalDate().atTime(MORNING_HOUR, 0).atZone(now.zone)
        if (morning.isAfter(now)) morning else morning.plusDays(1)
    } else {
        now.plusMinutes(choice.minutes.toLong())
    }
    return until.toInstant().toEpochMilli()
}

/** What the Close apps button says: "Close Leo's apps for 30 min", "Close everyone's apps until morning". */
internal fun closeLabel(who: String, choice: CloseFor): String {
    val whose = if (who == "everyone") "everyone's" else "$who's"
    return if (choice == CloseFor.MORNING) "Close $whose apps until morning" else "Close $whose apps for ${choice.label}"
}

/**
 * Close apps: who, how long, and one button that says what it will do. While a
 * child's apps are closed the sheet offers to open them again instead.
 */
@Composable
internal fun CloseAppsSheet(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    onDismiss: () -> Unit,
    onClose: (keys: Set<String>, untilMillis: Long) -> Unit,
) {
    var choice by rememberSaveable { mutableStateOf(kids.first().key) }
    var howLong by rememberSaveable { mutableStateOf(CloseFor.HALF_HOUR) }
    val name = whoLabel(choice, kids)
    val keys = if (choice == EVERYONE) kids.map { it.key }.toSet() else setOf(choice)
    val closedNow = choice != EVERYONE && live[choice]?.focus?.kind == FocusKind.CLOSED
    OkSheet("Close apps", onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, choice, everyone = true) { choice = it }
            Spacer(Modifier.height(16.dp))
        }
        if (closedNow) {
            SheetNote("$name's apps are closed until ${clock(live[choice]?.focus?.untilMinute ?: 0)}.")
            OkButton("Open $name's apps again", icon = OkIcons.Clock, onClick = { onClose(keys, 0L) })
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CloseFor.entries.forEach { c -> RuleChip(selected = howLong == c, onClick = { howLong = c }, label = c.label) }
            }
            SheetNote(
                "Every app closes at once. Calls, the home screen and Okiddo Kids keep working, and they can still ask " +
                    "you for an app. It needs the newest Okiddo Kids on their phone.",
            )
            OkButton(closeLabel(name, howLong), icon = OkIcons.Lock, onClick = { onClose(keys, closeUntil(howLong, ZonedDateTime.now())) })
        }
    }
}

/** The amounts Give time offers in one tap. */
internal val GIVE_MINUTES = listOf(15, 30, 60)

/** What the Give time button says: "Give Leo 15 min of YouTube". */
internal fun giveLabel(name: String, minutes: Int, app: String?): String =
    if (app == null) "Give $name $minutes min" else "Give $name $minutes min of $app"

/** What is left of an app today, under its name: "Time is up", "20 min left". */
internal fun leftLine(app: TimedApp): String = if (app.leftMinutes <= 0) "Time is up" else "${app.leftMinutes} min left"

/**
 * Give time: who, which app, how much, and one button that says what it will do
 * ("Give Leo 15 min of YouTube"). Only apps with a daily limit are offered: more
 * time means nothing for an app that is closed or has no limit.
 */
@Composable
internal fun GiveTimeSheet(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    onDismiss: () -> Unit,
    onGive: (key: String, app: TimedApp, minutes: Int) -> Unit,
) {
    var choice by rememberSaveable { mutableStateOf(kids.first().key) }
    var picked by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf(GIVE_MINUTES.first()) }
    val name = whoLabel(choice, kids)
    val apps = live[choice]?.timedApps
    val app = apps?.firstOrNull { it.packageName == picked } ?: apps?.firstOrNull()
    OkSheet("Give time", onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, choice, everyone = false) { choice = it }
            Spacer(Modifier.height(16.dp))
        }
        when {
            apps == null -> SheetNote("Loading $name's apps…")
            apps.isEmpty() -> SheetNote("$name has no app with a time a day yet. Set one on an app's page, then you can give more here.")
            else -> {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    apps.forEach { a ->
                        RuleChip(selected = a.packageName == app?.packageName, onClick = { picked = a.packageName }, label = a.label)
                    }
                }
                app?.let { Text(leftLine(it), style = OkType.small, color = AppTheme.colors.secondaryLabel) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GIVE_MINUTES.forEach { m ->
                        RuleChip(selected = minutes == m, onClick = { minutes = m }, label = if (m == HOUR_MINUTES) "1 hour" else "$m min")
                    }
                }
                SheetNote("It starts now on $name's phone and is for today only. The time a day you set stays the same.")
            }
        }
        OkButton(
            giveLabel(name, minutes, app?.label),
            icon = OkIcons.Clock,
            enabled = app != null,
            onClick = { app?.let { onGive(choice, it, minutes) } },
        )
    }
}

@Composable
private fun SheetNote(text: String) {
    Text(text, style = OkType.small, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 10.dp, bottom = 16.dp))
}

private const val HOUR_MINUTES = 60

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
