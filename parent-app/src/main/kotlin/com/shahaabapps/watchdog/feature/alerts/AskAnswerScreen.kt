package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import com.shahaabapps.watchdog.feature.overview.Hue
import com.shahaabapps.watchdog.feature.overview.coverBrush
import com.shahaabapps.watchdog.feature.overview.coverColors
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.util.MINUTE_MS
import kotlinx.coroutines.flow.map

/**
 * One ask, opened "for more" (prototype "ans"): the child and the app on the child's own
 * colour, then a card with what is asked, a length of time to give in 5-minute steps, and
 * the two answers. An ask that changes a rule for good (an install, screenshots, set hours)
 * has no length: its yes still opens the confirm it always had. The page closes itself once
 * the ask is answered; an ask that is gone when it opens says so.
 */
@Composable
fun AskAnswerScreen(onBack: () -> Unit, viewModel: AlertsViewModel = hiltViewModel()) {
    val name by viewModel.childName.collectAsStateWithLifecycle()
    val childKey by viewModel.childKey.collectAsStateWithLifecycle()
    val requests by viewModel.pendingRequests.collectAsStateWithLifecycle()
    val read by viewModel.asksRead.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val request = requests.firstOrNull { it.id == viewModel.initialRequestId }
    // The ask stays on the page while its answer is on the way, and while the page slides away.
    var last by remember { mutableStateOf<TimeRequest?>(null) }
    if (request != null) last = request
    var answered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.messages.collect { OkToasts.show(it) } }
    val gone = request == null
    LaunchedEffect(answered, gone, busy) { if (answered && gone && !busy) onBack() }

    val shown = request ?: last.takeIf { answered }
    if (shown == null && read) {
        AnsweredPage(onBack)
        return
    }
    // The child's own deep colour, as on the cover of their page.
    val cover = coverColors(childColorOf(childKey))
    // The clock and battery in white on the deep cover, whatever the app's theme; they follow the theme again on leaving.
    NavyStatusBar()
    RisingPage(shown?.id) {
        Column(Modifier.fillMaxSize().drawBehind { drawRect(coverBrush(cover, size)) }) {
            Box(Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp)) {
                OkSkyBack(onBack)
            }
            when {
                shown != null -> AskPage(shown, name, childKey, viewModel, enabled = !busy && !gone) { answered = true }
                else -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LoadingView() }
            }
        }
    }
}

/** The ask is no longer waiting: answered on another phone, by the other parent, or taken back. A plain page says so. */
@Composable
private fun AnsweredPage(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = "", onBack = onBack)
        EmptyCard(
            title = str(R.string.pv_answered),
            body = str(R.string.pv_nothing_is_waiting_here),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            icon = OkIcons.Check,
            color = Hue.GREEN,
        )
    }
}

/** The white card rising from the bottom of the page, which holds the answers. */
@Composable
private fun AnswerCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .background(AppTheme.colors.card)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 30.dp),
        content = content,
    )
}

/** The child standing with the app beside them, then the card for [request]. [onAnswered] hears every answer given. */
@Composable
private fun ColumnScope.AskPage(
    request: TimeRequest,
    name: String,
    childKey: String,
    viewModel: AlertsViewModel,
    enabled: Boolean,
    onAnswered: () -> Unit,
) {
    val who = name.ifBlank { str(R.string.p_your_child) }
    val icons by viewModel.appIcons.collectAsStateWithLifecycle()
    val used by remember(request.id) { viewModel.usedToday(request) }.collectAsStateWithLifecycle(null)
    val now by remember { tickerFlow(MINUTE_MS).map { System.currentTimeMillis() } }.collectAsState(System.currentTimeMillis())
    val quick = AskText.quickApproveMinutes(request.kind, request.minutes)
    var minutes by rememberSaveable(request.id) { mutableIntStateOf(quick) }
    var more by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }

    val icon = icons[request.appPackage]
    AskHero(childKey, request, icon, Modifier.weight(1f))
    AnswerCard {
        Text(
            askLine(who, request.kind, request.appLabel, request.minutes),
            style = OkType.headline.copy(fontSize = 25.sp, lineHeight = 29.sp).tracked(LINE_TRACKING),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().rise().semantics { heading() },
        )
        Text(
            // "3 min ago. 1 h used today", as the prototype joins them.
            listOfNotNull(
                askWhen(request.createdAtMillis, now, request.phone),
                used?.let { str(R.string.py_x_used_today, giveLength(it)) },
            ).joinToString(". "),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().rise(),
        )
        if (quick > 0) {
            MinutesToGive(minutes, most = maxOf(GIVE_MOST, quick)) { minutes = it }
        } else {
            Text(ruleLine(request), style = OkType.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().rise())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.rise()) {
            OkSoftButton(
                str(R.string.p_not_now),
                onClick = { onAnswered(); viewModel.answerHere(request, name, allow = false) },
                modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                enabled = enabled,
            )
            OkButton(
                if (quick > 0) str(R.string.pv_give_x, giveLength(minutes)) else ruleYes(request.kind),
                onClick = {
                    if (quick > 0) {
                        onAnswered()
                        viewModel.answerHere(request, name, allow = true, give = minutes)
                    } else {
                        confirm = true
                    }
                },
                modifier = Modifier.weight(YES_WIDTH),
                enabled = enabled,
            )
        }
        if (quick > 0) MoreLink(canApproveForGood(request.kind, request.appPackage), enabled) { more = true }
    }
    if (more) {
        MoreAnswersSheet(
            ask = AskShown(request, name, childKey, icon),
            minutes = minutes,
            onMinutes = { minutes = it },
            viewModel = viewModel,
            onAnswered = onAnswered,
            onDismiss = { more = false },
        )
    }
    // A yes that changes a rule for good is confirmed first, as it always was.
    if (confirm) ApproveDialogs(request, viewModel, onDismiss = { confirm = false }, onAnswered = onAnswered)
}

/**
 * The child's figure in two pale rings, with the app's tile at their shoulder, as large as the
 * room over the card allows.
 */
@Composable
private fun AskHero(childKey: String, request: TimeRequest, icon: String?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val wide = minOf(maxHeight, maxWidth, FIGURE_MOST)
        if (wide < FIGURE_LEAST) return@BoxWithConstraints
        Box(
            Modifier.rise().drawBehind {
                drawCircle(Color.White.copy(alpha = RING_OUTER), size.width * RING_OUTER_OF_FIGURE)
                drawCircle(Color.White.copy(alpha = RING_INNER), size.width * RING_INNER_OF_FIGURE)
            },
        ) {
            ChildFigure(childKey, wide, fade = false)
            if (AskText.isAboutApp(request.kind, request.appLabel)) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = wide * APP_FROM_END, bottom = wide * APP_FROM_FOOT)
                        .softShadow(8.dp, APP_SHAPE)
                        .clip(APP_SHAPE)
                        .background(Color.White)
                        .padding(4.dp),
                ) {
                    AppIcon(icon, request.appLabel, size = wide * APP_OF_FIGURE)
                }
            }
        }
    }
}

/**
 * The length to give: 5 minutes less or more around the number, on one soft bar, and three usual
 * lengths under it. The number, the chosen chip and the button change together, at once.
 */
@Composable
private fun MinutesToGive(minutes: Int, most: Int, onChange: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    fun step(to: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onChange(to)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().rise().clip(STEPPER_SHAPE).background(AppTheme.colors.soft).padding(8.dp),
    ) {
        StepButton(OkIcons.Minus, str(R.string.pv_5_minutes_less), enabled = minutes > GIVE_STEP) {
            step((minutes - GIVE_STEP).coerceAtLeast(GIVE_STEP))
        }
        Text(
            giveLength(minutes),
            style = OkType.bigNumber.copy(fontSize = 34.sp, lineHeight = 40.sp).tracked(NUMBER_TRACKING),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        StepButton(OkIcons.Plus, str(R.string.pv_5_minutes_more), enabled = minutes < most) {
            step((minutes + GIVE_STEP).coerceAtMost(most))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().rise()) {
        GIVE_CHIPS.forEach { m ->
            GiveChip(AskText.duration(m), minutes == m, Modifier.weight(1f)) { onChange(m) }
        }
    }
}

/** One usual length: 56 dp tall, blue when it is the one chosen, white with a thin line when not. */
@Composable
private fun GiveChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(Shapes.secondButton)
            .background(if (selected) AppTheme.colors.primary else AppTheme.colors.card)
            .then(if (selected) Modifier else Modifier.border(1.5.dp, AppTheme.colors.strongLine, Shapes.secondButton))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text,
            style = OkType.label.copy(fontSize = 17.sp, lineHeight = 20.sp),
            color = if (selected) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/** A white button with one mark, on the soft bar: less, more. 48 dp. */
@Composable
private fun StepButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else STEP_OFF)
            .softShadow(2.dp, STEP_SHAPE)
            .clip(STEP_SHAPE)
            .background(AppTheme.colors.card)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
    }
}

/** Under the answers: the way to the other ways of saying yes. It names only the ones this ask has. */
@Composable
private fun MoreLink(lasting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Shapes.secondButton)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Text(
            if (lasting) str(R.string.pv_until_a_time_always_or_with_screenshots) else str(R.string.p_until_a_time),
            style = OkType.label,
            color = AppTheme.colors.primary,
            textAlign = TextAlign.Center,
        )
    }
}

/** What saying yes does, for an ask that changes a rule for good. */
private fun ruleLine(request: TimeRequest): String = when (request.kind) {
    RequestKind.ALLOW_INSTALL -> str(R.string.pv_it_comes_from_outside_the_play_store)
    RequestKind.LIFT_HOURS -> liftHoursMessage(request.appLabel)
    else -> str(R.string.pb_x_will_be_opened_with_screenshots, request.appLabel.ifBlank { str(R.string.p_the_app) })
}

/** The yes of an ask that changes a rule for good; it opens that rule's confirm. */
private fun ruleYes(kind: RequestKind): String = when (kind) {
    RequestKind.ALLOW_INSTALL -> str(R.string.pv_allow_it)
    RequestKind.LIFT_HOURS -> str(R.string.p_remove_hours)
    else -> str(R.string.p_allow_with_screenshots)
}

/** The yes is this much wider than Not now (prototype: 1fr 1.55fr). */
private const val YES_WIDTH = 1.55f

/** One step of the length to give, which is also the least. */
private const val GIVE_STEP = 5

/** The most the stepper gives, as the prototype's: two hours. An ask for more than that can still be given whole. */
private const val GIVE_MOST = 120
private val GIVE_CHIPS = listOf(15, 30, 60)
private const val STEP_OFF = 0.4f
private val FIGURE_MOST = 300.dp
private val FIGURE_LEAST = 90.dp

/** The app's tile beside the figure, as parts of the figure's width: its size, and how far in from the end and the foot. */
private const val APP_OF_FIGURE = 0.22f
private const val APP_FROM_END = 0.06f
private const val APP_FROM_FOOT = 0.2f
private val APP_SHAPE = RoundedCornerShape(16.dp)

/** The two pale rings behind the figure: how wide (as radii, in figure widths) and how faint. */
private const val RING_OUTER_OF_FIGURE = 0.77f
private const val RING_INNER_OF_FIGURE = 0.5f
private const val RING_OUTER = 0.15f
private const val RING_INNER = 0.17f

private val CARD_SHAPE = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val STEPPER_SHAPE = RoundedCornerShape(28.dp)
private val STEP_SHAPE = RoundedCornerShape(21.dp)

/** The letter spacing of the ask and of the minutes, as the design sets titles and numbers. */
private const val LINE_TRACKING = -0.028f
private const val NUMBER_TRACKING = -0.04f
