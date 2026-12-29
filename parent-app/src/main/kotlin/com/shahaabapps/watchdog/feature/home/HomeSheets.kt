package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.feature.kids.isLongName
import com.shahaabapps.watchdog.feature.kids.tilesPerRow
import java.time.ZonedDateTime

/** Who a sheet's button will act on, in its own words: "Leo", "Leo and Emma", "everyone". */
internal fun whoLabel(chosen: Set<String>, kids: List<HomeKid>): String {
    val names = kids.filter { it.key in chosen }.map { it.name }
    return when {
        kids.size > 1 && names.size == kids.size -> str(R.string.pb_everyone)
        names.size == 2 -> str(R.string.family_x_and_y, names[0], names[1])
        names.size > 2 -> str(R.string.pb_x_children, names.size)
        else -> names.firstOrNull().orEmpty()
    }
}

/** "Leo's", "everyone's", "Leo and Emma's". */
internal fun whose(who: String): String = "$who's"

/** The one child a sheet acts on, when it is exactly one. */
private fun only(chosen: Set<String>, kids: List<HomeKid>): HomeKid? = kids.singleOrNull { it.key in chosen }.takeIf { chosen.size == 1 }

/**
 * Ring: who, which device when that child has several, a message, and one button
 * that says what it will do ("Ring Leo's Pixel 7a"). With one child the "who"
 * step is skipped.
 */
@Composable
internal fun RingSheet(
    kids: List<HomeKid>,
    onDismiss: () -> Unit,
    onRing: (keys: Set<String>, message: String, only: Set<String>) -> Unit,
) {
    var chosen by rememberSaveable(stateSaver = KeysSaver) { mutableStateOf(setOf(kids.first().key)) }
    var device by rememberSaveable { mutableStateOf(ALL_DEVICES) }
    var message by rememberSaveable { mutableStateOf("") }
    val kid = only(chosen, kids)
    val phone = kid?.phones?.firstOrNull { it.id == device }
    OkSheet(str(R.string.p_ring_a_device), onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, chosen, everyone = true) { chosen = it; device = ALL_DEVICES }
            Spacer(Modifier.height(16.dp))
        }
        if (kid != null && kid.merged) {
            SheetLabel(str(R.string.p_which_device))
            DeviceRow(kid.phones, phone?.id ?: ALL_DEVICES, all = true) { device = it }
            Spacer(Modifier.height(14.dp))
        }
        Text(
            str(R.string.p_it_rings_loudly_even_on_silent),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        Text(
            str(R.string.p_add_a_message_if_you_like),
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
        CupertinoTextField(value = message, onValueChange = { message = it }, placeholder = str(R.string.p_or_write_your_own))
        Spacer(Modifier.height(16.dp))
        OkButton(
            ringLabel(whoLabel(chosen, kids), phone?.label),
            icon = OkIcons.Bell,
            onClick = { onRing(chosen, message.trim(), setOfNotNull(phone?.id)) },
        )
    }
}

/** What the Ring button says: "Ring Leo", "Ring Leo's Pixel 7a". */
internal fun ringLabel(who: String, device: String?): String = if (device == null) str(R.string.p_ring_x, who) else str(
    R.string.p_ring_x_x,
    whose(who),
    device,
)

/**
 * See a screen: who, which device when they have several, and one button ("See
 * Leo's screen"). The picture shows on that device's page when it has sent it.
 */
@Composable
internal fun SeeScreenSheet(kids: List<HomeKid>, onDismiss: () -> Unit, onSee: (key: String, phoneId: String) -> Unit) {
    var choice by rememberSaveable { mutableStateOf(kids.first().key) }
    var device by rememberSaveable { mutableStateOf("") }
    val kid = kids.firstOrNull { it.key == choice } ?: kids.first()
    val phone = kid.phones.firstOrNull { it.id == device } ?: kid.phones.firstOrNull { it.id == kid.phoneId } ?: kid.phones.first()
    OkSheet(str(R.string.p_see_a_screen), onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, setOf(choice), everyone = false) { choice = it.first(); device = "" }
            Spacer(Modifier.height(16.dp))
        }
        if (kid.merged) {
            SheetLabel(str(R.string.p_which_device))
            DeviceRow(kid.phones, phone.id, all = false) { device = it }
            Spacer(Modifier.height(14.dp))
        }
        Text(
            str(R.string.p_you_see_what_is_on_the_screen, kid.name),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        val what = if (kid.merged) str(R.string.p_see_x_x, whose(kid.name), phone.label) else str(R.string.p_see_x_screen, whose(kid.name))
        OkButton(what, icon = OkIcons.Screen, onClick = { onSee(kid.key, phone.id) })
    }
}

/** How long Close apps can last. */
internal enum class CloseFor(val label: String, val minutes: Int) {
    HALF_HOUR(str(R.string.pb_x_min, HOUR_MINUTES / 2), HOUR_MINUTES / 2),
    HOUR(str(R.string.pb_1_hour), HOUR_MINUTES),
    TWO_HOURS(str(R.string.pb_2_hours), 2 * HOUR_MINUTES),
    MORNING(str(R.string.p_until_morning), 0),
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
internal fun closeLabel(who: String, choice: CloseFor): String =
    if (choice == CloseFor.MORNING) str(R.string.p_close_x_apps_until_morning, whose(who)) else str(
        R.string.p_close_x_apps_for_x,
        whose(who),
        choice.label,
    )

/** The device of a child whose apps are closed now, if any: every device is looked at, not only the one shown. */
internal fun closedDevice(live: HomeLive?): FocusNow? =
    (live?.devices?.mapNotNull { it.focus } ?: listOfNotNull(live?.focus)).firstOrNull { it.kind == FocusKind.CLOSED }
        ?: live?.focus?.takeIf { it.kind == FocusKind.CLOSED }

/**
 * Close all apps: who, for how long, and one button that says what it will do.
 * It always covers every device of a child. While a child's apps are closed on
 * any device the sheet offers to open them again instead.
 */
@Composable
internal fun CloseAppsSheet(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    onDismiss: () -> Unit,
    onClose: (keys: Set<String>, untilMillis: Long) -> Unit,
) {
    var chosen by rememberSaveable(stateSaver = KeysSaver) { mutableStateOf(setOf(kids.first().key)) }
    var several by rememberSaveable { mutableStateOf(false) }
    var howLong by rememberSaveable { mutableStateOf(CloseFor.HOUR) }
    val name = whoLabel(chosen, kids)
    val kid = only(chosen, kids)
    val closed = kid?.let { closedDevice(live[it.key]) }
    val devices = kids.filter { it.key in chosen }.maxOfOrNull { it.phones.size } ?: 1
    OkSheet(str(R.string.p_close_all_apps), onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, chosen, everyone = true, several = several) { chosen = it }
            SeveralSwitch(kids, several) { several = it; if (!it) chosen = setOf(chosen.firstOrNull() ?: kids.first().key) }
            Spacer(Modifier.height(12.dp))
        }
        if (closed != null) {
            SheetNote(str(R.string.p_x_apps_are_closed_until_x, whose(name), clock(closed.untilMinute)))
            OkButton(str(R.string.p_open_x_apps, whose(name)), icon = OkIcons.Sun, onClick = { onClose(chosen, 0L) })
        } else {
            SheetLabel(str(R.string.p_for_how_long))
            CloseFor.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c ->
                        PickButton(c.label, selected = howLong == c, onClick = { howLong = c }, modifier = Modifier.weight(1f))
                    }
                }
            }
            SheetNote(closeNote(devices))
            OkButton(closeLabel(name, howLong), onClick = { onClose(chosen, closeUntil(howLong, ZonedDateTime.now())) })
        }
    }
}

/** What Close apps says under its choices; with several devices it says that all of them close. */
internal fun closeNote(devices: Int): String {
    val where = if (devices > 1) str(R.string.p_it_closes_the_apps_on_every_device) else ""
    val rest = if (devices > 1) str(R.string.pb_calls_keep_working_devices) else str(R.string.pb_calls_keep_working_phone)
    return where + rest
}

/** The amounts Give time offers in one tap. */
internal val GIVE_MINUTES = listOf(15, 30, 60)

/**
 * What the Give time button says: "Give Leo 15 min of YouTube", and "on each"
 * when it goes to several devices, since each counts its own time.
 */
internal fun giveLabel(name: String, minutes: Int, app: String?, onEach: Boolean = false): String {
    val what = if (app == null) str(R.string.p_give_x_x_min, name, minutes) else str(R.string.p_give_x_x_min_of_x, name, minutes, app)
    return if (onEach) str(R.string.p_x_on_each, what) else what
}

/** What is left of an app today, under its name: "Time is up", "20m left". Blank when it differs between children. */
internal fun leftLine(app: TimedApp): String = when {
    app.leftMinutes < 0 -> ""
    app.leftMinutes == 0 -> str(R.string.p_time_is_up)
    else -> str(R.string.p_x_m_left, app.leftMinutes)
}

/** The tile that gives to every app with a time a day at once. */
private const val EVERY_APP = "*"

/** "All" in a row of devices. */
internal const val ALL_DEVICES = ""

/**
 * The apps Give time offers for [kids] on [device] (or on all their devices):
 * every app with a time a day, once each. For one child on several devices it
 * carries the least left of any device; across several children the time left
 * is not one number, so it is left out (-1).
 */
internal fun giveChoices(kids: List<HomeKid>, live: Map<String, HomeLive>, device: String): List<TimedApp>? {
    val devices = kids.flatMap { kid ->
        val all = live[kid.key]?.devices ?: return null
        all.filter { device == ALL_DEVICES || it.phoneId == device }
    }
    if (devices.any { it.timedApps == null }) return null
    val one = kids.size == 1
    return devices.flatMap { it.timedApps.orEmpty() }
        .groupBy { it.packageName }
        .map { (_, same) -> same.minBy { it.leftMinutes }.let { if (one) it else it.copy(leftMinutes = -1) } }
        .sortedWith(compareBy<TimedApp> { it.leftMinutes }.thenBy { it.label.lowercase() })
}

/**
 * Give more time: who, on which device, how long, for which app, and one button
 * that says what it will do ("Give Leo 15 min"). Only apps with a daily limit are
 * offered: more time means nothing for an app that is closed or has no limit.
 */
@Composable
internal fun GiveTimeSheet(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    onDismiss: () -> Unit,
    onGive: (keys: Set<String>, only: Set<String>, apps: List<TimedApp>, minutes: Int) -> Unit,
) {
    var chosen by rememberSaveable(stateSaver = KeysSaver) { mutableStateOf(setOf(kids.first().key)) }
    var several by rememberSaveable { mutableStateOf(false) }
    var device by rememberSaveable { mutableStateOf(ALL_DEVICES) }
    var picked by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf(GIVE_MINUTES.first()) }
    val name = whoLabel(chosen, kids)
    val kid = only(chosen, kids)
    val phone = kid?.phones?.firstOrNull { it.id == device }
    val apps = giveChoices(kids.filter { it.key in chosen }, live, phone?.id ?: ALL_DEVICES)
    val given = when {
        apps.isNullOrEmpty() -> emptyList()
        picked == EVERY_APP -> apps
        else -> listOf(apps.firstOrNull { it.packageName == picked } ?: apps.first())
    }
    OkSheet(str(R.string.p_give_more_time), onDismiss) {
        if (kids.size > 1) {
            WhoRow(kids, chosen, everyone = true, several = several) { chosen = it; device = ALL_DEVICES }
            SeveralSwitch(kids, several) { several = it; if (!it) chosen = setOf(chosen.firstOrNull() ?: kids.first().key) }
            Spacer(Modifier.height(12.dp))
        }
        if (kid != null && kid.merged) {
            SheetLabel(str(R.string.p_on_which_device))
            DeviceRow(kid.phones, phone?.id ?: ALL_DEVICES, all = true) { device = it }
            Spacer(Modifier.height(16.dp))
        }
        SheetLabel(str(R.string.p_how_long))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GIVE_MINUTES.forEach { m ->
                val label = if (m == HOUR_MINUTES) str(R.string.pb_1_hour) else str(R.string.pb_x_min, m)
                PickButton(label, selected = minutes == m, onClick = { minutes = m }, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        SheetLabel(str(R.string.p_for_which_app))
        when {
            apps == null -> SheetNote(str(R.string.p_loading_x_apps, whose(name)))
            apps.isEmpty() -> SheetNote(str(R.string.p_no_app_has_a_time_a_day_yet_set))
            else -> AppChoices(apps, given, minutes, onPick = { picked = it })
        }
        Spacer(Modifier.height(16.dp))
        val onEach = kid != null && kid.merged && phone == null
        OkButton(
            giveLabel(name, minutes, given.singleOrNull()?.label, onEach),
            enabled = given.isNotEmpty(),
            onClick = { onGive(chosen, setOfNotNull(phone?.id), given, minutes) },
        )
    }
}

/** The apps to give time for, up to three to a full row, then "Every app" when there is more than one. */
@Composable
private fun AppChoices(apps: List<TimedApp>, chosen: List<TimedApp>, minutes: Int, onPick: (String) -> Unit) {
    val every = chosen.size > 1
    val tiles: List<TimedApp?> = if (apps.size > 1) apps + null else apps
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fullRows(tiles, PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { app ->
                    val selected = if (app == null) every else !every && chosen.firstOrNull()?.packageName == app.packageName
                    WhoTile(selected = selected, onClick = { onPick(app?.packageName ?: EVERY_APP) }, modifier = Modifier.weight(1f)) {
                        if (app != null) {
                            AppIcon(app.icon, app.label, size = 36.dp)
                        } else {
                            Icon(OkIcons.Grid, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            app?.label ?: str(R.string.p_every_app),
                            style = OkType.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        val line = if (app != null) leftLine(app) else str(R.string.p_x_min_each, minutes)
                        if (line.isNotEmpty()) {
                            Text(
                                line,
                                style = OkType.small,
                                color = if (app?.leftMinutes == 0) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A question above a row of choices: "How long?". */
@Composable
private fun SheetLabel(text: String) {
    Text(text, style = OkType.label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 10.dp))
}

/** One of a few answers side by side: white with an edge, filled blue when chosen. */
@Composable
internal fun PickButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(if (selected) AppTheme.colors.primary else AppTheme.colors.card)
            .border(1.dp, if (selected) AppTheme.colors.primary else AppTheme.colors.separator, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            style = OkType.label,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A child's devices to choose from, by their own names, with "All" first when
 * [all] is offered. Up to three to a full row; a long model name wraps.
 */
@Composable
internal fun DeviceRow(phones: List<HomePhone>, choice: String, all: Boolean, onChoose: (String) -> Unit) {
    val options = (if (all) listOf(HomePhone(ALL_DEVICES, str(R.string.p_all))) else emptyList()) + phones
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fullRows(options, PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { phone ->
                    PickButton(phone.label, phone.id == choice, { onChoose(phone.id) }, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun SheetNote(text: String) {
    Text(text, style = OkType.small, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 10.dp, bottom = 16.dp))
}

private const val HOUR_MINUTES = 60

/**
 * Faces to choose from, in equal tiles and full rows: up to four side by side
 * (three when a name is long), more share out over the rows. "Everyone" comes
 * last, drawn as the children's faces overlapping. With [several], a tap adds
 * or takes away one child; otherwise it chooses that child alone.
 */
@Composable
internal fun WhoRow(
    kids: List<HomeKid>,
    chosen: Set<String>,
    everyone: Boolean,
    several: Boolean = false,
    onChoose: (Set<String>) -> Unit,
) {
    val tiles = kids + (if (everyone) listOf<HomeKid?>(null) else emptyList())
    val rows = fullRows(tiles, tilesPerRow(kids.map { it.name }, WHO_ROW_MAX))
    val all = kids.map { it.key }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            val face = if (row.size > PER_ROW) 44.dp else 56.dp
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kid ->
                    val selected = when {
                        kid == null -> chosen == all
                        several -> kid.key in chosen
                        else -> chosen == setOf(kid.key)
                    }
                    val tap = {
                        onChoose(
                            when {
                                kid == null -> all
                                !several -> setOf(kid.key)
                                // The last one chosen stays: a sheet always acts on somebody.
                                kid.key in chosen -> (chosen - kid.key).ifEmpty { chosen }
                                else -> chosen + kid.key
                            },
                        )
                    }
                    WhoTile(selected, tap, Modifier.weight(1f).fillMaxHeight(), several = several && kid != null) {
                        if (kid != null) ChildFace(kid.name, kid.key, size = face) else FacesTogether(kids, face)
                        // A name is never cut: a long one is set smaller and may take a second line.
                        val name = kid?.name ?: str(R.string.p_everyone)
                        Text(
                            name,
                            style = if (isLongName(name)) OkType.label.copy(fontSize = 13.sp, lineHeight = 16.sp) else OkType.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** "Choose more than one" under the faces, for a family of three or more: with two, "Everyone" already says it. */
@Composable
private fun SeveralSwitch(kids: List<HomeKid>, several: Boolean, onChange: (Boolean) -> Unit) {
    if (kids.size < SEVERAL_FROM) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = several, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (several) AppTheme.colors.primary else Color.Transparent)
                .border(1.5.dp, if (several) AppTheme.colors.primary else AppTheme.colors.separator, RoundedCornerShape(7.dp)),
        ) {
            if (several) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
        Text(
            str(R.string.p_choose_more_than_one),
            style = OkType.label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** One person to choose: soft grey, and pale blue with a blue edge when chosen. */
@Composable
private fun WhoTile(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    several: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = WHO_TILE_HEIGHT)
            .clip(shape)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.soft)
            .then(if (selected) Modifier.border(2.dp, AppTheme.colors.primary, shape) else Modifier)
            .selectable(selected = selected, role = if (several) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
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
internal val RING_MESSAGES = listOf(str(R.string.p_where_are_you), str(R.string.p_call_me_please), str(R.string.p_dinner_is_ready), str(
    R.string.p_come_home_please,
))

/** Keeps the chosen children across a rotation. */
private val KeysSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

private const val WHO_ROW_MAX = 4
private val WHO_TILE_HEIGHT = 112.dp
private const val PER_ROW = 3
private const val SEVERAL_FROM = 3
