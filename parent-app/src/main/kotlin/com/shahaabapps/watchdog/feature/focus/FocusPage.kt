package com.shahaabapps.watchdog.feature.focus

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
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
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/** Which of a child's two closed times a page is about. */
enum class FocusKind { Bedtime, School }

/** The bedtimes offered in one tap above the Bedtime editor: 8 PM to 10 PM by half hours. */
private val QUICK_BEDTIMES = List(5) { 20 * MINUTES_PER_HOUR + it * SLOT_MINUTES }

/** The tour's name for the Rules page: the guide runs here, on this page. */
private const val RULES_SCREEN = "rules"

/** The step of the guide that names the Save button. */
private const val SAVE_STEP = "focus.save"

/**
 * Bedtime or School as a page of its own, with a back arrow: the same times,
 * the same save and the same question before unsaved changes are dropped as in
 * the Focus times sheet, for one window. The other window is saved as it is.
 */
@Composable
fun FocusWindowPage(kind: FocusKind, focusVm: FocusViewModel, focus: FocusSettings?, childName: String, onDismiss: () -> Unit) {
    val apps by focusVm.installedApps.collectAsStateWithLifecycle()
    val sealed by focusVm.sealed.collectAsStateWithLifecycle()
    FocusWindowPage(kind, WindowSource(focus, sealed, apps, childName, save = focusVm::save), onDismiss)
}

/**
 * Where a window's page gets its times and its apps, and where Save sends them:
 * one child's, or (Rules for every child at once) all of them. [who] is who the
 * page is for ("Leo", "both children"); [note] is a line said under it.
 */
internal class WindowSource(
    val focus: FocusSettings?,
    val sealed: Boolean,
    val apps: List<InstalledApp>,
    val who: String,
    val note: String? = null,
    val save: (FocusSettings) -> Unit,
)

/** The page itself, from any [source]. */
@Composable
internal fun FocusWindowPage(kind: FocusKind, source: WindowSource, onDismiss: () -> Unit) {
    var dirty by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    val look = if (kind == FocusKind.Bedtime) bedtimeLook() else schoolLook()
    if (askDiscard) {
        ConfirmDialog(
            title = str(R.string.p_discard_changes),
            message = str(R.string.p_your_changes_to_focus_times_havent),
            confirmText = str(R.string.p_discard),
            cancelText = str(R.string.p_keep_editing),
            onConfirm = { askDiscard = false; dirty = false; onDismiss() },
            onDismiss = { askDiscard = false },
        )
    }
    // "Show me how": a finger drawn over the bars. Any touch on the page ends it, and then does what it always does.
    var demo by remember { mutableStateOf(false) }
    val endOnTouch = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) demo = false
            }
        }
    }
    Box(endOnTouch) {
        WindowPageBody(kind, look, source, DemoState(demo) { demo = it }, onDirtyChange = { dirty = it }, onDismiss) {
            if (dirty) askDiscard = true else onDismiss()
        }
    }
}

/** Whether "Show me how" is playing, and the way to start and end it. */
private class DemoState(val playing: Boolean, val set: (Boolean) -> Unit)

/** The page under its header: the editor once the times are read, and what stands in for it until then. */
@Composable
private fun WindowPageBody(
    kind: FocusKind,
    look: WindowLook,
    source: WindowSource,
    demo: DemoState,
    onDirtyChange: (Boolean) -> Unit,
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
            else -> WindowPageEditor(
                kind = kind,
                look = look,
                initial = focus,
                source = source,
                demo = demo,
                onDirtyChange = onDirtyChange,
                onSave = { settings ->
                    source.save(settings)
                    onDismiss()
                },
            )
        }
    }
}

/** The page's editor: the one window of [initial] that [kind] names, edited as a draft until Save. */
@Composable
private fun WindowPageEditor(
    kind: FocusKind,
    look: WindowLook,
    initial: FocusSettings,
    source: WindowSource,
    demo: DemoState,
    onDirtyChange: (Boolean) -> Unit,
    onSave: (FocusSettings) -> Unit,
) {
    val bedtime = kind == FocusKind.Bedtime
    val saved = if (bedtime) initial.bedtime else initial.school
    val defaults = if (bedtime) DEFAULTS.bedtime else DEFAULTS.school.copy(days = AppLook.schoolDays())
    var window by remember { mutableStateOf(saved) }
    // Bars only when they can show the times as they are: a saved 9:10 PM opens in Custom.
    var custom by remember { mutableStateOf(!onHalfHours(saved.startMinute, saved.endMinute)) }
    var confirmLong by remember { mutableStateOf(false) }
    val dirty = window != saved
    LaunchedEffect(dirty) { onDirtyChange(dirty) }
    val change: (FocusWindow) -> Unit = { next -> window = if (bedtime) next else followWeekend(window, next, AppLook.schoolDays()) }
    val save = { onSave(if (bedtime) initial.copy(bedtime = window) else initial.copy(school = window)) }
    if (confirmLong) {
        LongWindowDialog(look.title, window, source.who, onConfirm = { confirmLong = false; save() }, onDismiss = { confirmLong = false })
    }
    val tour = LocalTour.current
    val target = if (bedtime) "focus.bedtime" else "focus.school"
    // With animations removed in the phone's settings the finger is not played: the guide's steps explain it.
    val still = rememberReducedMotion()
    val steps = tour?.let { running -> { if (!running.active) running.start(pageSteps(target)) } }
    LaunchedEffect(custom, window.enabled) { if (custom || !window.enabled) demo.set(false) }

    Text(
        str(R.string.px_for_x, source.who.ifBlank { str(R.string.pb_your_child) }),
        style = OkType.body,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    // For every child at once: whose times these are, when the children's are not the same.
    source.note?.let { note ->
        Text(
            note,
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (window.enabled) {
        if (bedtime) QuickBedtimes(window.startMinute) { change(window.copy(startMinute = it)) }
        CupertinoCard(modifier = Modifier.tourTarget(target)) {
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
        val next = if (on) switchedOn(window, defaults) else window.copy(enabled = false)
        // Switching on may bring the usual times back: choose the view again for them.
        if (on) custom = !onHalfHours(next.startMinute, next.endMinute)
        change(next)
    }
    // Days and apps stand on the page whether the window is on or off, as the design has them.
    DaysAndApps(look, window, source.apps, change, onCard = false)
    CupertinoPrimaryButton(
        // The button says what saving will do, in words.
        text = pageSaveWords(bedtime, window),
        // A window over about 16 hours closes the phone nearly all day: ask first.
        onClick = { if (isLongWindow(window)) confirmLong = true else save() },
        modifier = Modifier.padding(top = 4.dp).tourTarget(SAVE_STEP),
        // The page's plain button, 54 tall, as the design's "Done".
        big = false,
    )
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

/** The guide's steps for this page's hours and its Save button, shown here and not on Home, where the guide was written for. */
private fun pageSteps(target: String): List<TourStep> =
    FeatureGuides.steps(FeatureGuides.FOCUS)
        .filter { it.target == target || it.target == SAVE_STEP }
        .map { it.copy(screen = RULES_SCREEN, scene = null) }

/** What the page's save button says: "Rest from 9:00 PM to 7:00 AM", or "Save" when the window is off. */
internal fun pageSaveWords(bedtime: Boolean, window: FocusWindow): String = when {
    !window.enabled -> str(R.string.p_save)
    bedtime -> str(R.string.pe_rest_from_x_to_x, clock(window.startMinute), clock(window.endMinute))
    else -> str(R.string.pe_school_from_x_to_x, clock(window.startMinute), clock(window.endMinute))
}

/** A quick bedtime as its chip writes it: "8 PM", and "8:30" between the hours. */
internal fun quickTime(minute: Int): String =
    if (minute % MINUTES_PER_HOUR == 0) shortClock(minute) else clock(minute).substringBefore(' ')

/** Five bedtimes in a row, the one in use filled blue. A tap sets when bedtime starts; Save sends it. */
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

/**
 * The window's switch as a tile: its icon, its name and "Tap to switch it off".
 * On, the tile takes the icon's pale colour. The whole tile is the switch.
 */
@Composable
private fun SwitchTile(look: WindowLook, on: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (on) look.hue.fill() else AppTheme.colors.card)
            .border(1.5.dp, if (on) Color.Transparent else AppTheme.colors.separator, shape)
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
