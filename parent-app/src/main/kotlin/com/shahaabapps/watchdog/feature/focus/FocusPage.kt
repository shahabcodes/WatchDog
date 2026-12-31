package com.shahaabapps.watchdog.feature.focus

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourStep
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.GuideWords
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import kotlinx.coroutines.delay

/** Which of a child's two closed times a page is about. */
enum class FocusKind { Bedtime, School }

/** The bedtimes offered in one tap above the Bedtime editor: 8 PM to 10 PM by half hours. */
private val QUICK_BEDTIMES = List(5) { 20 * MINUTES_PER_HOUR + it * SLOT_MINUTES }

/** The tour's name for the Rules page: the guide runs here, on this page. */
private const val RULES_SCREEN = "rules"

/** The step of the guide that names the button at the bottom of the page. */
private const val SAVE_STEP = "focus.save"

/** The hours' card stands this much further in than the rest of the page, on a phone at least this wide. */
private val HOURS_INSET = 20.dp
private const val INSET_FROM_WIDTH = 380

/** How long after the last touch a change is sent; never while a finger is still down. */
private const val SAVE_AFTER_MS = 500L

/**
 * Bedtime or School as a page of its own, with a back arrow, for one window.
 * Every touch is saved, as the design has it, and the bottom button is "Done";
 * the other window is saved as it is. Hours that would close the phone most of
 * the day are still asked about first, and are not sent without a yes.
 */
@Composable
fun FocusWindowPage(kind: FocusKind, focusVm: FocusViewModel, focus: FocusSettings?, childName: String, onDismiss: () -> Unit) {
    val apps by focusVm.installedApps.collectAsStateWithLifecycle()
    val sealed by focusVm.sealed.collectAsStateWithLifecycle()
    FocusWindowPage(kind, WindowSource(focus, sealed, apps, childName, save = focusVm::save), onDismiss)
}

/**
 * Where a window's page gets its times and its apps, and where each change is sent:
 * one child's, or (Rules for every child at once) all of them. [who] is who the
 * page is for ("Leo", "both children"); [note] is a line said under it.
 */
internal class WindowSource(
    val focus: FocusSettings?,
    val sealed: Boolean,
    val apps: List<InstalledApp>,
    val who: String,
    val note: String? = null,
    /** Saves the times; the note, when there is one, is for the place they are sent to to say once they are saved. */
    val save: (FocusSettings, SaveNote?) -> Unit,
    /** Writes earlier times back when Undo is tapped, and says so; without it they are saved as any others. */
    val putBack: ((FocusSettings) -> Unit)? = null,
)

/** What Back and "Done" do while the editor is on the page: a change still waiting is sent first. Null without an editor. */
private class Leave {
    var ask: (() -> Unit)? = null
}

/** The page itself, from any [source]. */
@Composable
internal fun FocusWindowPage(kind: FocusKind, source: WindowSource, onDismiss: () -> Unit) {
    val look = if (kind == FocusKind.Bedtime) bedtimeLook() else schoolLook()
    val leave = remember { Leave() }
    // "Show me how": a finger drawn over the bars. Any touch on the page ends it, and then does what it always does.
    var demo by remember { mutableStateOf(false) }
    // Once the page has been touched, the finger no longer comes by itself on this visit.
    var touched by remember { mutableStateOf(false) }
    // While a finger is down nothing is sent: a pull or a turn that rests on the way is not finished.
    var held by remember { mutableStateOf(false) }
    val watchTouch = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                held = event.changes.any { it.pressed }
                if (event.type == PointerEventType.Press) {
                    demo = false
                    touched = true
                }
            }
        }
    }
    Box(watchTouch) {
        WindowPageBody(kind, look, source, DemoState(demo, touched, held) { demo = it }, leave, onDismiss) {
            leave.ask?.invoke() ?: onDismiss()
        }
    }
}

/**
 * Whether "Show me how" is playing, whether the page was touched on this visit, whether a finger is on it now
 * ([held]), and the way to start and end the demo.
 */
private class DemoState(val playing: Boolean, val touched: Boolean, val held: Boolean, val set: (Boolean) -> Unit)

/** The page under its header: the editor once the times are read, and what stands in for it until then. */
@Composable
private fun WindowPageBody(
    kind: FocusKind,
    look: WindowLook,
    source: WindowSource,
    demo: DemoState,
    leave: Leave,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
) {
    RulesSubPage(title = look.title, onBack = onBack) {
        val focus = source.focus
        when {
            // Shown in place of the editor: saving its defaults would replace the real times.
            source.sealed -> Text(str(R.string.pz_focus_times_cant_be_opened), style = MaterialTheme.typography.bodyLarge)
            // Not read yet: the editor starts from what it is first given, so it waits for the real times.
            focus == null -> LoadingView(label = str(R.string.p_loading_the_focus_times))
            else -> WindowPageEditor(kind, look, initial = focus, source = source, demo = demo, leave = leave, onDone = onDismiss)
        }
    }
}

/**
 * Whether [next] has to be asked about before it is sent: it closes the phone most of the day, and
 * those hours were not said yes to on this visit. [agreed] is the window last said yes to here, null
 * until then (hours that were long before the page opened are asked about too); after a yes the same
 * hours are not asked about again when only a day or an app changes.
 */
internal fun asksBeforeSaving(next: FocusWindow, agreed: FocusWindow?): Boolean =
    isLongWindow(next) && !(agreed != null && agreed.startMinute == next.startMinute && agreed.endMinute == next.endMinute)

/**
 * The page's editor: the one window of [initial] that [kind] names. A change is sent once the
 * finger has rested, so a pull across the bars is one save; Back and "Done" send what still waits.
 */
@Composable
private fun WindowPageEditor(
    kind: FocusKind,
    look: WindowLook,
    initial: FocusSettings,
    source: WindowSource,
    demo: DemoState,
    leave: Leave,
    onDone: () -> Unit,
) {
    val bedtime = kind == FocusKind.Bedtime
    val saved = windowOf(initial, kind)
    val defaults = if (bedtime) DEFAULTS.bedtime else DEFAULTS.school.copy(days = AppLook.schoolDays())
    var window by remember { mutableStateOf(saved) }
    // Bars only when they can show the times as they are: a saved 9:10 PM opens in Custom.
    var custom by remember { mutableStateOf(!onHalfHours(saved.startMinute, saved.endMinute)) }
    // The window last sent from this page, and the one last said yes to when it closes most of the day.
    var sent by remember { mutableStateOf(saved) }
    var agreed by remember { mutableStateOf<FocusWindow?>(null) }
    var confirmLong by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    // Switching the window off opens the phone in these hours: it is asked about, and nothing is sent until a yes.
    var askOff by remember { mutableStateOf(false) }
    // The newest times read and the newest place to send them: the other window goes back exactly as it is saved.
    val latest by rememberUpdatedState(initial)
    val dest by rememberUpdatedState(source)
    val change: (FocusWindow) -> Unit = { next -> window = if (bedtime) next else followWeekend(window, next, AppLook.schoolDays()) }
    val settingsWith: (FocusWindow) -> FocusSettings = { if (bedtime) latest.copy(bedtime = it) else latest.copy(school = it) }
    val send: (FocusWindow) -> Unit = { next ->
        val before = sent
        sent = next
        // Undo writes the window back as it was last sent from here, and the page shows it again.
        val undo = {
            window = before
            sent = before
            if (!onHalfHours(before.startMinute, before.endMinute)) custom = true
            val put = settingsWith(before)
            dest.putBack?.invoke(put) ?: dest.save(put, SaveNote(str(R.string.pw_put_back)))
        }
        dest.save(settingsWith(next), windowNote(look.title, dest.who, bedtime, before, next, undo))
    }
    LaunchedEffect(window, demo.held) {
        if (window == sent || demo.held) return@LaunchedEffect
        delay(SAVE_AFTER_MS)
        // A window over about 16 hours closes the phone nearly all day: ask first, send nothing until then.
        if (asksBeforeSaving(window, agreed)) confirmLong = true else send(window)
    }
    val leaveNow = {
        when {
            window == sent -> onDone()
            asksBeforeSaving(window, agreed) -> { leaving = true; confirmLong = true }
            else -> { send(window); onDone() }
        }
    }
    DisposableEffect(Unit) {
        leave.ask = leaveNow
        // Left another way (another child chosen, a notification opened): a change still waiting is not sent,
        // because by then the page may no longer be this child's.
        onDispose { leave.ask = null }
    }
    if (confirmLong) {
        LongWindowDialog(
            look.title, window, source.who,
            onConfirm = {
                confirmLong = false
                agreed = window
                send(window)
                if (leaving) onDone()
            },
            onDismiss = { confirmLong = false; leaving = false },
        )
    }
    if (askOff) {
        ConfirmDialog(
            title = str(R.string.pr5_turn_x_off, look.title),
            message = str(R.string.pr5_apps_stay_open_for_x, source.who.ifBlank { str(R.string.pb_your_child) }),
            confirmText = str(R.string.py_rules_turn_it_off),
            cancelText = str(R.string.py_rules_keep_it_on),
            onConfirm = { askOff = false; change(window.copy(enabled = false)) },
            onDismiss = { askOff = false },
        )
    }
    val tour = LocalTour.current
    val target = if (bedtime) "focus.bedtime" else "focus.school"
    // With animations removed in the phone's settings the finger is not played: the guide's steps explain it.
    val still = rememberReducedMotion()
    val steps = tour?.let { running -> { if (!running.active) running.start(pageSteps(target)) } }
    LaunchedEffect(custom, window.enabled) { if (custom || !window.enabled) demo.set(false) }
    // The first time this page is seen the finger shows the pull by itself, once; never with animations removed.
    DemoOnFirstVisit(
        page = if (bedtime) DEMO_PAGE_BEDTIME else DEMO_PAGE_SCHOOL,
        ready = window.enabled && !custom && !demo.touched,
    ) { demo.set(true) }

    WindowPageWho(source)
    if (window.enabled) {
        if (bedtime) QuickBedtimes(window.startMinute) { change(window.copy(startMinute = it)) }
        CupertinoCard(modifier = Modifier.padding(horizontal = hoursInset()).tourTarget(target)) {
            HoursPanel(
                look = look,
                window = window,
                custom = custom,
                onCustomChange = { custom = it },
                onChange = change,
                onShowHow = if (still) steps else ({ demo.set(true) }),
                demo = demo.playing && !still,
                onDemoEnd = { demo.set(false) },
            )
        }
        CallsNote(window, Modifier.fillMaxWidth(), centered = true)
    }
    SwitchTile(look, window.enabled) { on ->
        if (on) {
            val next = switchedOn(window, defaults)
            // Switching on may bring the usual times back: choose the view again for them.
            custom = !onHalfHours(next.startMinute, next.endMinute)
            change(next)
        } else {
            askOff = true
        }
    }
    // Days and apps stand on the page whether the window is on or off, as the design has them.
    DaysAndApps(look, window, source.apps, change, onCard = false)
    // The design's "Done", 54 tall: everything above is already sent, or is sent now.
    CupertinoPrimaryButton(
        text = str(R.string.p_done),
        onClick = leaveNow,
        modifier = Modifier.padding(top = 4.dp).tourTarget(SAVE_STEP),
        big = false,
    )
}

/** How much further in the hours' card stands: not at all on a narrow phone, where the bars need the room. */
@Composable
private fun hoursInset(): Dp = if (LocalConfiguration.current.screenWidthDp >= INSET_FROM_WIDTH) HOURS_INSET else 0.dp

/** Who the page is for, and under it whose times these are when the children's are not the same. */
@Composable
private fun WindowPageWho(source: WindowSource) {
    Text(
        str(R.string.px_for_x, source.who.ifBlank { str(R.string.pb_your_child) }),
        style = OkType.body,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    source.note?.let { note ->
        Text(
            note,
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * [settings] with one window switched on or off, as that window's page would
 * save it: a window never really set comes on with the usual times and days, and
 * one set before keeps its own. For the switches on Rules, which save at once.
 */
internal fun withWindowSwitched(settings: FocusSettings, kind: FocusKind, on: Boolean): FocusSettings {
    val bedtime = kind == FocusKind.Bedtime
    val before = if (bedtime) settings.bedtime else settings.school
    val defaults = if (bedtime) DEFAULTS.bedtime else DEFAULTS.school.copy(days = AppLook.schoolDays())
    val turned = if (on) switchedOn(before, defaults) else before.copy(enabled = false)
    return if (bedtime) settings.copy(bedtime = turned) else settings.copy(school = followWeekend(before, turned, AppLook.schoolDays()))
}

/** The window of [settings] that [kind] names. */
internal fun windowOf(settings: FocusSettings, kind: FocusKind): FocusWindow =
    if (kind == FocusKind.Bedtime) settings.bedtime else settings.school

/**
 * The guide's steps for this page's hours and its bottom button, shown here and not on Home, where the
 * guide was written for. The button is "Done" on this page: its step says that changes are already sent.
 */
private fun pageSteps(target: String): List<TourStep> =
    FeatureGuides.steps(FeatureGuides.FOCUS)
        .filter { it.target == target || it.target == SAVE_STEP }
        .map { step ->
            val here = step.copy(screen = RULES_SCREEN, scene = null)
            if (step.target == SAVE_STEP) here.copy(title = GuideWords.of(DONE_STEP_TITLE), text = GuideWords.of(DONE_STEP_TEXT)) else here
        }

private const val DONE_STEP_TITLE = "Done"
private const val DONE_STEP_TEXT = "Each change is sent to your child's phone as you make it. This closes the page."

/** A quick bedtime as its chip writes it: "8 PM", and "8:30" between the hours. */
internal fun quickTime(minute: Int): String =
    if (minute % MINUTES_PER_HOUR == 0) shortClock(minute) else clock(minute).substringBefore(' ')

/** Five bedtimes in a row, the one in use filled blue. A tap sets when bedtime starts. */
@Composable
private fun QuickBedtimes(start: Int, onPick: (Int) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        QUICK_BEDTIMES.forEach { minute ->
            val on = minute == start
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(if (on) AppTheme.colors.primary else AppTheme.colors.card)
                    .border(1.5.dp, if (on) Color.Transparent else AppTheme.colors.strongLine, shape)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(minute) },
            ) {
                Text(
                    quickTime(minute),
                    style = OkType.label.copy(fontSize = 17.sp, lineHeight = 19.sp),
                    color = if (on) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The switch tile takes this long to change colour. */
private const val TILE_FADE_MS = 200

/**
 * The window's switch as a tile: its icon, its name and "Tap to switch it off".
 * On, the tile takes the icon's pale colour. The whole tile is the switch.
 */
@Composable
private fun SwitchTile(look: WindowLook, on: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    // The tile's colour comes and goes rather than jumping.
    val fade = if (rememberReducedMotion()) snap<Color>() else tween(TILE_FADE_MS)
    val fill by animateColorAsState(if (on) look.hue.fill() else AppTheme.colors.card, fade, label = "tile")
    val edge by animateColorAsState(if (on) Color.Transparent else AppTheme.colors.separator, fade, label = "edge")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(1.5.dp, edge, shape)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
            HueIcon(look.icon, look.hue, off = !on, onTint = on)
            Box(Modifier.weight(1f))
            CupertinoSwitch(checked = on, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { })
        }
        Text(
            look.title,
            style = OkType.label.copy(fontWeight = OkWeight.Title),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            str(if (on) R.string.px_tap_to_switch_it_off else R.string.px_tap_to_switch_it_on),
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}
