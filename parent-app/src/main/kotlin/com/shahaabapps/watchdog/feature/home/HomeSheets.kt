package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkBareSheet
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceWord
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.feature.kids.isLongName
import com.shahaabapps.watchdog.feature.kids.tilesPerRow
import java.time.ZonedDateTime

/** Who a sheet's button will act on, in its own words: "Leo", "both", "Leo and Emma", "everyone". */
internal fun whoLabel(chosen: Set<String>, kids: List<HomeKid>): String {
    val names = kids.filter { it.key in chosen }.map { it.name }
    return when {
        kids.size == 2 && names.size == 2 -> str(R.string.py_both_lower)
        kids.size > 1 && names.size == kids.size -> str(R.string.pb_everyone)
        names.size == 2 -> str(R.string.family_x_and_y, names[0], names[1])
        names.size > 2 -> str(R.string.pb_x_children, names.size)
        else -> names.firstOrNull().orEmpty()
    }
}

/** "Leo's", "everyone's", "Leo and Emma's". */
internal fun whose(who: String): String = str(R.string.pw_whose, who)

/** The child a sheet opens on: the one asked for by [first] when the family has them, else the first child. */
internal fun firstKey(kids: List<HomeKid>, first: String?): String = kids.firstOrNull { it.key == first }?.key ?: kids.first().key

/** The one child a sheet acts on, when it is exactly one. */
private fun only(chosen: Set<String>, kids: List<HomeKid>): HomeKid? = kids.singleOrNull { it.key in chosen }.takeIf { chosen.size == 1 }

/**
 * Ring: who, which device when that child has several, a message, and one button
 * that says what it will do ("Ring Leo's phone"). One child is rung at a time.
 * With one child the "who" step is skipped. A child with several devices starts on
 * their phone. Once it rings the sheet stays open and says so under a swinging bell
 * ("Ringing Leo's phone"), with the ready messages to send after it and "Stop ringing".
 * [follow] stops it and tells when the child stopped it on the device: the sheet then
 * closes and a note says so. With [startRinging] it rings [first] as it opens.
 */
@Composable
internal fun RingSheet(
    kids: List<HomeKid>,
    onDismiss: () -> Unit,
    onRing: (keys: Set<String>, message: String, only: Set<String>) -> Unit,
    follow: RingFollow,
    first: String? = null,
    startRinging: Boolean = false,
) {
    var chosen by rememberSaveable(stateSaver = KeysSaver) { mutableStateOf(setOf(firstKey(kids, first))) }
    var device by rememberSaveable { mutableStateOf(firstDevice(only(chosen, kids))) }
    var message by rememberSaveable { mutableStateOf("") }
    var ringing by rememberSaveable { mutableStateOf(startRinging) }
    // Rung as the sheet opened, once: not again when the phone is turned.
    var rungAtOpen by rememberSaveable { mutableStateOf(false) }
    val kid = only(chosen, kids)
    val phone = kid?.phones?.firstOrNull { it.id == device }
    val devices = kids.any { it.merged || onlyDevice(it) != null }
    val inWords = phone?.inWords ?: onlyDevice(kid)
    val who = whoLabel(chosen, kids)
    if (ringing) {
        val rung = setOfNotNull(phone?.id)
        LaunchedEffect(Unit) {
            if (startRinging && !rungAtOpen) {
                rungAtOpen = true
                onRing(chosen, "", rung)
            }
        }
        val answered by remember(follow, chosen, rung) { follow.answered(chosen, rung) }.collectAsStateWithLifecycle(false)
        // Once they stopped it on the device there is nothing left to stop: the sheet goes and a note says so.
        LaunchedEffect(answered) {
            if (answered) {
                OkToasts.show(str(R.string.ps_x_stopped_the_ring, who))
                onDismiss()
            }
        }
        RingingSheet(
            title = ringingLabel(who, inWords, merged = kid?.merged == true),
            who = who,
            sent = message,
            onDismiss = onDismiss,
            onMessage = { text ->
                message = text
                onRing(chosen, text, rung)
            },
            onStop = {
                val stopped = stoppedLabel(who, inWords, merged = kid?.merged == true)
                follow.stop(chosen, rung) { ok -> OkToasts.show(if (ok) stopped else str(R.string.p_that_didnt_go_through_try_again)) }
                onDismiss()
            },
        )
        return
    }
    // With the child already known the sheet is named for them: "Ring Leo's phone".
    val title = when {
        kids.size == 1 -> ringLabel(who, inWords, merged = kid?.merged == true)
        devices -> str(R.string.p_ring_a_device)
        else -> str(R.string.py_ring_a_phone)
    }
    ActionSheet(title, onDismiss) {
        val gap = sheetGap(kids.size)
        if (kids.size > 1) {
            WhoRow(kids, chosen, everyone = false) { chosen = it; device = firstDevice(only(it, kids)) }
            Spacer(Modifier.height(gap))
        }
        if (kid != null && kid.merged) {
            SheetLabel(str(R.string.p_which_device), kids.size)
            DeviceRow(kid.phones, phone?.id ?: ALL_DEVICES, all = true) { device = it }
            Spacer(Modifier.height(gap))
        }
        SheetNote(str(R.string.qj_it_rings_loudly_until_x_answers, who), gap)
        SheetLabel(str(R.string.p_add_a_message_if_you_like), kids.size)
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            RING_MESSAGES.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { text ->
                        ReadyMessage(text, chosen = message == text, modifier = Modifier.weight(1f)) {
                            message = if (message == text) "" else text
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        CupertinoTextField(value = message, onValueChange = { message = it }, placeholder = str(R.string.p_or_write_your_own))
        Spacer(Modifier.height(gap))
        OkButton(
            ringLabel(who, inWords, merged = kid?.merged == true),
            icon = OkIcons.Bell,
            onClick = {
                message = message.trim()
                ringing = true
                onRing(chosen, message, setOfNotNull(phone?.id))
            },
        )
    }
}

/**
 * The Ring sheet once it rings: the swinging bell, what is ringing ([title]) and that it stops when
 * [who] answers, the ready messages in one row that scrolls sideways (each rings again with that
 * message, [onMessage]) and "Stop ringing" ([onStop]). [sent] is the message that went with the
 * last ring ("" for none). A drag down or a tap outside closes the sheet and leaves it ringing.
 */
@Composable
private fun RingingSheet(title: String, who: String, sent: String, onDismiss: () -> Unit, onMessage: (String) -> Unit, onStop: () -> Unit) {
    OkBareSheet(onDismiss) {
        // The bell hangs from the sheet's top edge: the picture starts above the sheet's own first line.
        RingingBell(ringing = true, Modifier.offset(y = -BELL_RISES))
        Text(
            title,
            style = OkType.sheetTitle.copy(fontSize = 22.sp, lineHeight = 27.sp, letterSpacing = (-0.03).em),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
        )
        Text(
            str(R.string.qj_loud_even_on_silent_it_stops_when_x_answers, who),
            style = OkType.body.copy(fontSize = 15.sp, lineHeight = 20.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 12.dp),
        )
        SheetLabel(str(if (sent.isBlank()) R.string.pv_send_a_message_too else R.string.pv_message_sent), 1)
        // One row, out to both edges of the sheet, that scrolls sideways.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .layout { measurable, constraints ->
                    val side = SHEET_SIDE.roundToPx()
                    val row = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + 2 * side))
                    layout(constraints.maxWidth, row.height) { row.place(-side, 0) }
                }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SHEET_SIDE),
        ) {
            RING_MESSAGES.forEach { text ->
                // The one that was sent stays marked; tapping it again does not ring a second time.
                ReadyMessage(text, chosen = sent == text, side = 16.dp) { if (sent != text) onMessage(text) }
            }
        }
        // A message of the parent's own that went with the ring.
        if (sent.isNotBlank() && sent !in RING_MESSAGES) {
            Spacer(Modifier.height(9.dp))
            SheetNote(str(R.string.pv_x_in_quotes, sent), 0.dp)
        }
        Spacer(Modifier.height(16.dp))
        OkDangerButton(str(R.string.qd_stop_ringing), onClick = onStop)
    }
}

/** How far the bell's picture rises over the ringing sheet's first line, and the room at a sheet's sides. */
private val BELL_RISES = 14.dp
private val SHEET_SIDE = 20.dp

/**
 * A sheet opened from Home: over it, for a moment, the tapped action still springing back to its tile.
 * [footer] stays in sight under what scrolls ([OkSheet]).
 */
@Composable
private fun ActionSheet(
    title: String,
    onDismiss: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    OkSheet(title, onDismiss, footer) {
        HeldOverSheet()
        content()
    }
}

/** A child's only device, in words, when it said it is a tablet or a computer; null for a phone, several devices, or one that has not said. */
internal fun onlyDevice(kid: HomeKid?): String? =
    kid?.phones?.singleOrNull()?.takeIf { it.kind != null && it.kind != DeviceKind.PHONE }?.let { deviceWord(it.kind) }

/** What the Ring button says: "Ring Leo's phone", "Ring Leo's tablet", "Ring Leo's Pixel 7a", and "Ring Leo" for all of several devices. */
internal fun ringLabel(who: String, device: String?, merged: Boolean = false): String = when {
    device != null -> str(R.string.p_ring_x_x, whose(who), device)
    merged -> str(R.string.p_ring_x, who)
    else -> str(R.string.py_ring_x_phone, whose(who))
}

/**
 * See a screen: who, which device when they have several, and one button ("See
 * Leo's screen"). The picture opens over the page when the device has sent it.
 */
@Composable
internal fun SeeScreenSheet(
    kids: List<HomeKid>,
    onDismiss: () -> Unit,
    onSee: (key: String, phoneId: String) -> Unit,
    first: String? = null,
) {
    var choice by rememberSaveable { mutableStateOf(firstKey(kids, first)) }
    var device by rememberSaveable { mutableStateOf("") }
    val kid = kids.firstOrNull { it.key == choice } ?: kids.first()
    val phone = kid.phones.firstOrNull { it.id == device } ?: kid.phones.firstOrNull { it.id == kid.phoneId } ?: kid.phones.first()
    ActionSheet(str(R.string.p_see_a_screen), onDismiss) {
        val gap = sheetGap(kids.size)
        if (kids.size > 1) {
            WhoRow(kids, setOf(choice), everyone = false) { choice = it.first(); device = "" }
            Spacer(Modifier.height(gap))
        }
        if (kid.merged) {
            SheetLabel(str(R.string.p_which_device), kids.size)
            DeviceRow(kid.phones, phone.id, all = false) { device = it }
            Spacer(Modifier.height(gap))
        }
        SheetNote(seeNote(kid, phone), gap)
        OkButton(seeLabel(kid, phone), icon = OkIcons.Screen, onClick = { onSee(kid.key, phone.id) })
    }
}

/**
 * Under See a screen: "You see what is on the phone right now". A child's only device goes by what it
 * said it is; one of several by its name ("on the tablet", "on the Pixel 7a").
 */
internal fun seeNote(kid: HomeKid, phone: HomePhone): String = when {
    kid.merged -> str(R.string.py_you_see_what_is_on_the_x, phone.inWords, kid.name)
    phone.kind == DeviceKind.TABLET || phone.kind == DeviceKind.COMPUTER ->
        str(R.string.py_you_see_what_is_on_the_x, deviceWord(phone.kind), kid.name)
    else -> str(R.string.py_you_see_what_is_on_the_phone, kid.name)
}

/** What the See a screen button says: "See Leo's screen", and "See Leo's tablet" for one of several devices. */
internal fun seeLabel(kid: HomeKid, phone: HomePhone): String =
    if (kid.merged) str(R.string.p_see_x_x, whose(kid.name), phone.inWords) else str(R.string.p_see_x_screen, whose(kid.name))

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

/** What the Close apps button says: "Close Leo's apps" for [one] child, else "Close the apps for both". */
internal fun closeLabel(who: String, one: Boolean): String =
    if (one) str(R.string.py_close_x_apps, whose(who)) else str(R.string.py_close_the_apps_for_x, who)

/** What the button that opens them again says: "Open Leo's apps", "Open the apps for both". */
internal fun openLabel(who: String, one: Boolean): String =
    if (one) str(R.string.p_open_x_apps, whose(who)) else str(R.string.py_open_the_apps_for_x, who)

/** The device of a child whose apps are closed now, if any: every device is looked at, not only the one shown. */
internal fun closedDevice(live: HomeLive?): FocusNow? =
    (live?.devices?.mapNotNull { it.focus } ?: listOfNotNull(live?.focus)).firstOrNull { it.kind == FocusKind.CLOSED }
        ?: live?.focus?.takeIf { it.kind == FocusKind.CLOSED }

/**
 * Close all apps: who, for how long, and one button that says what it will do.
 * It always covers every device of a child. While a child's apps are closed on
 * any device the sheet offers to open them again instead. While a child is in
 * bedtime it offers one more hour ([onOpenAtBedtime]), with closing one tap
 * under it; once that hour is given it offers closing again. With several
 * children chosen it opens when every one of them is closed or in bedtime.
 */
@Composable
internal fun CloseAppsSheet(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    onDismiss: () -> Unit,
    /** [howLong] is what was chosen; null when the apps are opened again (0 for [untilMillis]). */
    onClose: (keys: Set<String>, untilMillis: Long, howLong: CloseFor?) -> Unit,
    first: String? = null,
    onOpenAtBedtime: ((keys: Set<String>) -> Unit)? = null,
) {
    var chosen by rememberSaveable(stateSaver = KeysSaver) { mutableStateOf(setOf(firstKey(kids, first))) }
    var several by rememberSaveable { mutableStateOf(false) }
    var howLong by rememberSaveable { mutableStateOf(CloseFor.HOUR) }
    val name = whoLabel(chosen, kids)
    val kid = only(chosen, kids)
    val picked = kids.filter { it.key in chosen }
    // Those whose apps a parent closed, and those in bedtime with no hour given yet.
    val shut = picked.filter { closedDevice(live[it.key]) != null }
    val inBed = picked.filter { it !in shut && onOpenAtBedtime != null && asleepPhones(live[it.key]).isNotEmpty() }
    // Closing stays within reach at bedtime: one tap under the button brings the choices back.
    var closing by rememberSaveable { mutableStateOf(false) }
    // Every chosen child is closed one way or the other: the sheet opens their apps instead.
    val opening = picked.isNotEmpty() && shut.size + inBed.size == picked.size && (shut.isNotEmpty() || !closing)
    val devices = picked.maxOfOrNull { it.phones.size } ?: 1
    // With the child already known the sheet is named for them: "Close Leo's apps".
    val title = when {
        opening -> str(R.string.py_open_the_apps_again)
        kids.size == 1 -> closeLabel(name, one = true)
        else -> str(R.string.p_close_all_apps)
    }
    ActionSheet(title, onDismiss) {
        val gap = sheetGap(kids.size)
        if (kids.size > 1) {
            // "Everyone" chooses them all at once, so it also ends choosing one by one.
            WhoRow(kids, chosen, everyone = true, several = several, onEveryone = { several = false }) { chosen = it }
            SeveralLink(kids, several) { several = true }
            Spacer(Modifier.height(if (kids.size >= SEVERAL_FROM && !several) 3.dp else gap))
        }
        if (opening) {
            val until = shut.mapNotNull { closedDevice(live[it.key])?.untilMinute }.distinct()
            when {
                // Said only when it is true of all of them.
                inBed.isEmpty() && until.size == 1 -> SheetNote(str(R.string.py_they_are_closed_until_x, clock(until.single())), gap)
                shut.isEmpty() -> SheetNote(str(R.string.ph2_it_is_bedtime_they_open_for_one_more_hour), gap)
            }
            OkButton(
                openLabel(name, one = kid != null),
                icon = OkIcons.Sun,
                onClick = {
                    if (shut.isNotEmpty()) onClose(shut.map { it.key }.toSet(), 0L, null)
                    if (inBed.isNotEmpty()) onOpenAtBedtime?.invoke(inBed.map { it.key }.toSet())
                },
            )
            if (shut.isEmpty()) {
                Spacer(Modifier.height(9.dp))
                OkSmallButton(str(R.string.p_close_all_apps), onClick = { closing = true }, modifier = Modifier.fillMaxWidth())
            }
        } else {
            SheetLabel(str(R.string.p_for_how_long), kids.size)
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                CloseFor.entries.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEach { c ->
                            PickButton(c.label, selected = howLong == c, onClick = { howLong = c }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(gap))
            SheetNote(closeNote(devices), gap)
            OkButton(closeLabel(name, one = kid != null), onClick = { onClose(chosen, closeUntil(howLong, ZonedDateTime.now()), howLong) })
        }
    }
}

/** What Close apps says under its choices; with several devices it says that all of them close. */
internal fun closeNote(devices: Int): String {
    val where = when {
        devices == 2 -> str(R.string.py_on_both_devices) + " "
        devices > 2 -> str(R.string.p_it_closes_the_apps_on_every_device)
        else -> ""
    }
    val rest = if (devices > 1) str(R.string.pb_calls_keep_working_devices) else str(R.string.pb_calls_keep_working_phone)
    return where + rest
}

/** The amounts Give time offers in one tap. */
internal val GIVE_MINUTES = listOf(15, 30, 60)

/**
 * What the Give time button says: "Give Leo 15 min"; "on the Pixel 7a" for one
 * of several devices, and "on each" when it goes to all of them, since each
 * counts its own time. The app is the tile chosen above the button.
 */
internal fun giveLabel(name: String, minutes: Int, device: String? = null, onEach: Boolean = false): String {
    val length = if (minutes == HOUR_MINUTES) str(R.string.pb_1_hour) else str(R.string.pb_x_min, minutes)
    val what = str(R.string.py_give_x_x, name, length)
    return when {
        device != null -> str(R.string.py_x_on_the_x, what, device)
        onEach -> str(R.string.p_x_on_each, what)
        else -> what
    }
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
 * For several children at once every app with a limit gets it. A child with no
 * limit is told so, with the way to set one ([onSetLimit], by their phone).
 * For one child who is in bedtime it also offers every app for one more hour.
 * With [start] (a child is asking) and no [first], it opens on that child, the
 * minutes and the app they asked for.
 */
@Composable
internal fun GiveTimeSheet(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    onDismiss: () -> Unit,
    onGive: (keys: Set<String>, only: Set<String>, apps: List<TimedApp>, minutes: Int) -> Unit,
    onSetLimit: (phoneId: String) -> Unit = {},
    first: String? = null,
    onOpenAtBedtime: ((keys: Set<String>, only: Set<String>) -> Unit)? = null,
    start: GiveStart? = null,
) {
    // The child who is asking, unless the sheet was opened for another one.
    val asked = start?.takeIf { first == null && kids.any { kid -> kid.key == it.key } }
    var chosen by rememberSaveable(stateSaver = KeysSaver) { mutableStateOf(setOf(firstKey(kids, asked?.key ?: first))) }
    var several by rememberSaveable { mutableStateOf(false) }
    var device by rememberSaveable { mutableStateOf(ALL_DEVICES) }
    var picked by rememberSaveable { mutableStateOf(asked?.appPackage.orEmpty()) }
    var minutes by rememberSaveable { mutableIntStateOf(asked?.minutes ?: GIVE_MINUTES.first()) }
    val name = whoLabel(chosen, kids)
    val kid = only(chosen, kids)
    val phone = kid?.phones?.firstOrNull { it.id == device }
    val apps = giveChoices(kids.filter { it.key in chosen }, live, phone?.id ?: ALL_DEVICES)
    val given = when {
        apps.isNullOrEmpty() -> emptyList()
        kid == null || picked == EVERY_APP -> apps
        else -> listOf(apps.firstOrNull { it.packageName == picked } ?: apps.first())
    }
    // In bedtime on the device(s) chosen: the sheet also offers every app for one more hour.
    val asleep = kid != null && asleepPhones(live[kid.key]).any { phone == null || it == phone.id }
    val bedtimeHour: (() -> Unit)? = onOpenAtBedtime?.takeIf { asleep }?.let { open -> { open(chosen, setOfNotNull(phone?.id)) } }
    val gap = sheetGap(kids.size)
    // With an app to give to, the button stays in sight however many apps there are to choose from.
    val give: @Composable ColumnScope.() -> Unit = {
        val onEach = kid != null && kid.merged && phone == null
        OkButton(
            giveLabel(name, minutes, phone?.inWords, onEach),
            enabled = given.isNotEmpty(),
            onClick = { onGive(chosen, setOfNotNull(phone?.id), given, minutes) },
        )
        BedtimeHour(bedtimeHour, gap)
    }
    val noLimits = kid != null && apps != null && apps.isEmpty()
    ActionSheet(str(R.string.p_give_more_time), onDismiss, footer = give.takeUnless { noLimits }) {
        if (kids.size > 1) {
            WhoRow(kids, chosen, everyone = true, several = several, onEveryone = { several = false }) {
                chosen = it
                device = ALL_DEVICES
            }
            SeveralLink(kids, several) { several = true }
            Spacer(Modifier.height(if (kids.size >= SEVERAL_FROM && !several) 3.dp else gap))
        }
        if (kid != null && kid.merged) {
            SheetLabel(str(R.string.p_on_which_device), kids.size)
            DeviceRow(kid.phones, phone?.id ?: ALL_DEVICES, all = true) { device = it }
            Spacer(Modifier.height(gap))
        }
        if (kid != null && noLimits) {
            // Nothing to add to: the way to the child's Apps, where a limit is set.
            SheetNote(str(R.string.py_x_has_no_time_limits, name), gap)
            OkButton(str(R.string.py_set_a_time_limit), onClick = { onSetLimit(phone?.id ?: kid.phoneId) })
            BedtimeHour(bedtimeHour, gap)
            return@ActionSheet
        }
        SheetLabel(str(R.string.p_how_long), kids.size)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GIVE_MINUTES.forEach { m ->
                val label = if (m == HOUR_MINUTES) str(R.string.pb_1_hour) else str(R.string.pb_x_min, m)
                PickButton(label, selected = minutes == m, onClick = { minutes = m }, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(gap))
        if (kid == null) {
            SheetNote(str(R.string.py_every_app_with_a_time_limit_gets_it), gap)
        } else {
            SheetLabel(str(R.string.p_for_which_app), kids.size)
            if (apps == null) {
                SheetNote(str(R.string.p_loading_x_apps, whose(name)), 0.dp)
            } else {
                AppChoices(apps, given, minutes, onPick = { picked = it })
            }
            Spacer(Modifier.height(gap))
        }
    }
}

/** At bedtime, under Give time's own button: "Open the apps for one more hour". Nothing when [onOpen] is null. */
@Composable
private fun BedtimeHour(onOpen: (() -> Unit)?, gap: Dp) {
    if (onOpen == null) return
    Spacer(Modifier.height(gap))
    SheetNote(str(R.string.ph2_it_is_bedtime_they_open_for_one_more_hour), 9.dp)
    OkSmallButton(str(R.string.ph2_open_the_apps_for_one_more_hour), onOpen, Modifier.fillMaxWidth())
}

/** The apps to give time for, up to three to a full row, then "Every app" when there is more than one. */
@Composable
private fun AppChoices(apps: List<TimedApp>, chosen: List<TimedApp>, minutes: Int, onPick: (String) -> Unit) {
    val every = chosen.size > 1
    val tiles: List<TimedApp?> = if (apps.size > 1) apps + null else apps
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        fullRows(tiles, PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { app ->
                    val selected = if (app == null) every else !every && chosen.firstOrNull()?.packageName == app.packageName
                    WhoTile(
                        selected = selected,
                        onClick = { onPick(app?.packageName ?: EVERY_APP) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        look = APP_TILE,
                    ) {
                        if (app != null) {
                            AppIcon(app.icon, app.label, size = 44.dp)
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(AppTheme.colors.card),
                            ) {
                                val ink = ChildColor.VIOLET.tileInk(AppTheme.colors.dark)
                                Icon(OkIcons.Grid, contentDescription = null, tint = ink, modifier = Modifier.size(26.dp))
                            }
                        }
                        Text(
                            app?.label ?: str(R.string.p_every_app),
                            style = OkType.label.copy(
                                fontSize = 15.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.02).em,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                        val line = if (app != null) leftLine(app) else str(R.string.p_x_min_each, minutes)
                        if (line.isNotEmpty()) {
                            Text(
                                line,
                                style = OkType.body.copy(fontSize = 14.5.sp, lineHeight = 17.5.sp),
                                color = AppTheme.colors.secondaryLabel,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The space between a sheet's parts: closer once the faces take more than one row's worth of room. */
private fun sheetGap(children: Int): Dp = if (children > 2) 11.dp else 16.dp

/** A question above a row of choices: "How long?". */
@Composable
private fun SheetLabel(text: String, children: Int) {
    val roomy = children <= 2
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .padding(top = if (roomy) 2.dp else 0.dp, bottom = sheetGap(children))
            .heightIn(min = if (roomy) 34.dp else 28.dp),
    ) {
        Text(
            text,
            style = OkType.sheetTitle.copy(fontSize = 17.5.sp, lineHeight = 22.sp, letterSpacing = (-0.028).em),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** One of a few answers side by side: white with an edge, filled blue when chosen. */
@Composable
internal fun PickButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) AppTheme.colors.chosen else AppTheme.colors.card)
            .border(1.5.dp, if (selected) AppTheme.colors.chosen else AppTheme.colors.strongLine, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            style = OkType.label.copy(fontSize = 17.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.008).em),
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

/** A line of plain words in a sheet, with [below] under it. */
@Composable
private fun SheetNote(text: String, below: Dp) {
    Text(text, style = OkType.body, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(bottom = below))
}

private const val HOUR_MINUTES = 60

/** How a row of faces is drawn, by how many tiles it holds. */
internal class TileLook(
    val corner: Dp,
    val face: Dp,
    val top: Dp,
    val side: Dp,
    val bottom: Dp,
    /** Between the face and the name. */
    val gap: Dp,
    val text: Float,
    /** Between two tiles. */
    val between: Dp,
    /** The face sits beside the name instead of over it. */
    val sideways: Boolean = false,
)

/** One or two children: large tiles, and "Both" with the two faces together. */
private val TILE_BIG = TileLook(24.dp, 62.dp, top = 13.dp, side = 4.dp, bottom = 12.dp, gap = 7.dp, text = 17f, between = 9.dp)
private val TILE_FOUR = TileLook(22.dp, 52.dp, top = 11.dp, side = 2.dp, bottom = 10.dp, gap = 6.dp, text = 15.5f, between = 8.dp)
private val TILE_FIVE = TileLook(20.dp, 48.dp, top = 11.dp, side = 2.dp, bottom = 10.dp, gap = 6.dp, text = 14.5f, between = 6.dp)
private val TILE_SIX =
    TileLook(21.dp, 42.dp, top = 10.dp, side = 9.dp, bottom = 10.dp, gap = 7.dp, text = 14.5f, between = 8.dp, sideways = true)
private val TILE_MORE = TileLook(22.dp, 46.dp, top = 8.dp, side = 2.dp, bottom = 8.dp, gap = 4.dp, text = 15.5f, between = 8.dp)

/** An app to give time for. */
private val APP_TILE = TileLook(22.dp, 44.dp, top = 11.dp, side = 4.dp, bottom = 10.dp, gap = 0.dp, text = 15f, between = 9.dp)

/** The look of [tiles] faces in one sheet; [big] while the family has no more than two children. */
internal fun tileLook(tiles: Int, big: Boolean): TileLook = when {
    big -> TILE_BIG
    tiles <= WHO_ROW_MAX -> TILE_FOUR
    tiles == WHO_ROW_MAX + 1 -> TILE_FIVE
    tiles == WHO_ROW_MAX + 2 -> TILE_SIX
    else -> TILE_MORE
}

/** How many columns [tiles] faces share: up to four, five in one row, six in two rows of three. */
internal fun whoColumns(tiles: Int, most: Int): Int = when {
    tiles <= most -> tiles
    most == WHO_ROW_MAX && tiles == WHO_ROW_MAX + 1 -> tiles
    tiles == WHO_ROW_MAX + 2 -> PER_ROW
    else -> most
}

/**
 * Faces to choose from, in equal tiles and full rows. Two children have large
 * tiles with "Both" last, drawn as their faces overlapping. Three or more have
 * "Everyone" first, which is wider when that fills the last row. With
 * [several], a tap adds or takes away one child and each tile shows a tick;
 * otherwise it chooses that child alone.
 */
@Composable
internal fun WhoRow(
    kids: List<HomeKid>,
    chosen: Set<String>,
    everyone: Boolean,
    several: Boolean = false,
    onEveryone: () -> Unit = {},
    onChoose: (Set<String>) -> Unit,
) {
    val big = kids.size <= 2
    val all = kids.map { it.key }.toSet()
    val tiles: List<HomeKid?> = when {
        !everyone -> kids
        big -> kids + null
        else -> listOf<HomeKid?>(null) + kids
    }
    val look = tileLook(tiles.size, big)
    val columns = whoColumns(tiles.size, tilesPerRow(kids.map { it.name }, WHO_ROW_MAX))
    // "Everyone" takes the room left in a last row that would not be full.
    val spare = (columns - tiles.size % columns) % columns
    val wide = if (everyone && !big && spare == 1) 2 else 1
    val rows = if (wide > 1) {
        listOf(tiles.take(columns - 1)) + tiles.drop(columns - 1).chunked(columns)
    } else {
        fullRows(tiles, columns)
    }
    Column(verticalArrangement = Arrangement.spacedBy(look.between)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(look.between)) {
                row.forEach { kid ->
                    val selected = when {
                        kid == null -> chosen == all
                        several -> kid.key in chosen
                        else -> chosen == setOf(kid.key)
                    }
                    val tap = {
                        if (kid == null) onEveryone()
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
                    val weight = if (kid == null) wide.toFloat() else 1f
                    WhoTile(selected, tap, Modifier.weight(weight).fillMaxHeight(), several = several && kid != null, look = look) {
                        when {
                            kid != null -> ChildFace(kid.name, kid.key, size = look.face)
                            big -> FacesTogether(kids)
                            else -> EveryoneMark(look.face)
                        }
                        // A name is never cut: a long one is set smaller and may take a second line.
                        val name = kid?.name ?: if (big) str(R.string.px_both) else str(R.string.p_everyone)
                        val size = if (isLongName(name)) LONG_NAME_TEXT else look.text
                        Text(
                            name,
                            style = OkType.sheetTitle.copy(fontSize = size.sp, lineHeight = (size * NAME_LINE).sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (look.sideways) TextAlign.Start else TextAlign.Center,
                            modifier = if (look.sideways) Modifier.padding(start = look.gap) else Modifier.padding(top = look.gap),
                        )
                    }
                }
            }
        }
    }
}

/** "Choose more than one" under the faces, for a family of three or more: with two, "Both" already says it. */
@Composable
private fun SeveralLink(kids: List<HomeKid>, several: Boolean, onChoose: () -> Unit) {
    if (kids.size < SEVERAL_FROM || several) return
    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onChoose)
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp),
        ) {
            Text(
                str(R.string.p_choose_more_than_one),
                style = OkType.label.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.008).em),
                color = AppTheme.colors.accent,
            )
        }
    }
}

/** One person or app to choose: soft grey, and pale blue with a blue edge when chosen. */
@Composable
private fun WhoTile(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    several: Boolean = false,
    look: TileLook = TILE_BIG,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(look.corner)
    Box(modifier) {
        val tile = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(shape)
            .background(if (selected) chosenFill else AppTheme.colors.soft)
            .then(if (selected) Modifier.border(3.dp, AppTheme.colors.chosen, shape) else Modifier)
            .selectable(selected = selected, role = if (several) Role.Checkbox else Role.RadioButton, onClick = onClick)
        if (look.sideways) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = tile.heightIn(min = 62.dp).padding(start = look.side, end = 4.dp),
            ) { content() }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = tile.padding(start = look.side, end = look.side, top = look.top, bottom = look.bottom),
            ) { content() }
        }
        if (several) {
            val out = look.between < 8.dp || look.sideways
            TickMark(selected, Modifier.align(Alignment.TopEnd).offset(x = if (out) 3.dp else (-7).dp, y = if (out) (-5).dp else 7.dp))
        }
    }
}

/** The round tick on a tile while several children can be chosen. */
@Composable
private fun TickMark(on: Boolean, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(AppTheme.colors.card)
            .padding(if (on) 2.dp else 0.dp)
            .clip(CircleShape)
            .background(if (on) AppTheme.colors.chosen else AppTheme.colors.card)
            .then(if (on) Modifier else Modifier.border(2.dp, AppTheme.colors.strongLine, CircleShape)),
    ) {
        if (on) Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
    }
}

/** "Both": the two children's faces, the second half over the first. */
@Composable
private fun FacesTogether(kids: List<HomeKid>) {
    Row(Modifier.padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy((-27).dp)) {
        kids.take(2).forEachIndexed { i, kid ->
            // The second face has an edge in the card's colour, so the two read apart.
            val edge = if (i == 0) Color.Transparent else AppTheme.colors.card
            Box(Modifier.clip(CircleShape).background(edge).padding(3.dp)) { ChildFace(kid.name, kid.key, size = 54.dp) }
        }
    }
}

/** "Everyone" in a larger family: one dark round mark, not a crowd of faces. */
@Composable
private fun EveryoneMark(size: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).clip(CircleShape).background(EVERYONE_FILL)) {
        Icon(OkIcons.Users, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * EVERYONE_ICON))
    }
}

/** A ready-made message for Ring: tap to use it, tap again to take it back. */
@Composable
private fun ReadyMessage(text: String, chosen: Boolean, modifier: Modifier = Modifier, side: Dp = 8.dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (chosen) ink else AppTheme.colors.card)
            .border(1.5.dp, if (chosen) ink else AppTheme.colors.strongLine, shape)
            .selectable(selected = chosen, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = side, vertical = 4.dp),
    ) {
        Text(
            text,
            style = OkType.label.copy(fontSize = 15.5.sp, lineHeight = 18.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.008).em),
            color = if (chosen) AppTheme.colors.card else ink,
            textAlign = TextAlign.Center,
        )
    }
}

/** What Ring offers to say in one tap. */
internal val RING_MESSAGES = listOf(str(R.string.p_where_are_you), str(R.string.p_call_me_please), str(R.string.p_dinner_is_ready), str(
    R.string.p_come_home_please,
))

/** Keeps the chosen children across a rotation. */
private val KeysSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

private const val WHO_ROW_MAX = 4
private const val PER_ROW = 3
private const val SEVERAL_FROM = 3
private const val LONG_NAME_TEXT = 13f
private const val NAME_LINE = 1.2f
private const val EVERYONE_ICON = 0.52f
private val EVERYONE_FILL = Color(0xFF14213D)
