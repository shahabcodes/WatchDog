package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkChip
import com.shahaabapps.core.ui.components.OkEmpty
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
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
    val tint = childColorOf(childKey)
    val dark = AppTheme.colors.dark
    RisingPage(shown?.id) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tint.from(dark), tint.to(dark))))) {
            Box(Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp)) {
                OkRoundButton(OkIcons.Back, str(R.string.p_back), onBack)
            }
            when {
                shown != null -> AskPage(shown, name, childKey, viewModel, enabled = !busy && !gone) { answered = true }
                !read -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LoadingView() }
                else -> AnsweredCard(onBack)
            }
        }
    }
}

/** The ask is no longer waiting: answered on another phone, by the other parent, or taken back. */
@Composable
private fun ColumnScope.AnsweredCard(onBack: () -> Unit) {
    Box(Modifier.weight(1f))
    AnswerCard {
        OkEmpty(
            title = str(R.string.pv_answered),
            body = str(R.string.pv_nothing_is_waiting_here),
            icon = OkIcons.Check,
            onCard = true,
        )
        OkButton(str(R.string.p_done), onBack, big = false)
    }
}

/** The white card rising from the bottom of the page, which holds the answers. */
@Composable
private fun AnswerCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.sheet)
            .background(AppTheme.colors.card)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp),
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

    AskHero(childKey, request, icons[request.appPackage], Modifier.weight(1f))
    AnswerCard {
        Text(
            askLine(who, request.kind, request.appLabel, request.minutes),
            style = OkType.headline,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.rise().semantics { heading() },
        )
        Text(
            listOfNotNull(
                askWhen(request.createdAtMillis, now, request.phone),
                used?.let { str(R.string.py_x_used_today, AskText.duration(it)) },
            ).joinToString(" · "),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.rise(),
        )
        if (quick > 0) MinutesToGive(minutes) { minutes = it } else Text(ruleLine(request), style = OkType.body, modifier = Modifier.rise())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.rise()) {
            OkSoftButton(
                str(R.string.p_not_now),
                onClick = { onAnswered(); viewModel.answerHere(request, name, allow = false) },
                modifier = Modifier.weight(1f),
                enabled = enabled,
            )
            OkButton(
                if (quick > 0) str(R.string.pv_give_x, AskText.duration(minutes)) else ruleYes(request.kind),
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
                big = false,
            )
        }
        if (quick > 0) MoreLink(canApproveForGood(request.kind, request.appPackage), enabled) { more = true }
    }
    if (more) MoreAnswersSheet(request, name, viewModel, onAnswered) { more = false }
    // A yes that changes a rule for good is confirmed first, as it always was.
    if (confirm) ApproveDialogs(request, viewModel, onDismiss = { confirm = false }, onAnswered = onAnswered)
}

/** The child's figure with the app's icon at their side, as large as the room over the card allows. */
@Composable
private fun AskHero(childKey: String, request: TimeRequest, icon: String?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val wide = minOf(maxHeight, maxWidth, FIGURE_MOST)
        if (wide < FIGURE_LEAST) return@BoxWithConstraints
        Box(Modifier.rise()) {
            ChildFigure(childKey, wide, fade = false)
            if (AskText.isAboutApp(request.kind, request.appLabel)) {
                AppIcon(icon, request.appLabel, Modifier.align(Alignment.BottomEnd).padding(bottom = 10.dp), size = wide * APP_OF_FIGURE)
            }
        }
    }
}

/** The length to give: 5 minutes less or more around the number, and three usual lengths under it. */
@Composable
private fun MinutesToGive(minutes: Int, onChange: (Int) -> Unit) {
    val reduced = rememberReducedMotion()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().rise(),
    ) {
        StepButton(OkIcons.Minus, str(R.string.pv_5_minutes_less), enabled = minutes > GIVE_STEP) {
            onChange((minutes - GIVE_STEP).coerceAtLeast(GIVE_STEP))
        }
        AnimatedContent(
            targetState = minutes,
            transitionSpec = {
                if (reduced) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn(tween(NUMBER_MS)) togetherWith fadeOut(tween(NUMBER_MS))
            },
            label = "minutes",
        ) { shown ->
            Text(
                AskText.duration(shown),
                style = OkType.bigNumber.copy(fontSize = 38.sp, lineHeight = 44.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
        StepButton(OkIcons.Plus, str(R.string.pv_5_minutes_more), enabled = minutes < GIVE_MOST) {
            onChange((minutes + GIVE_STEP).coerceAtMost(GIVE_MOST))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().rise()) {
        GIVE_CHIPS.forEach { m ->
            OkChip(AskText.duration(m), selected = minutes == m, onClick = { onChange(m) }, modifier = Modifier.weight(1f), onCard = true)
        }
    }
}

/** A round soft button with one mark: less, more. 56 dp. */
@Composable
private fun StepButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .alpha(if (enabled) 1f else STEP_OFF)
            .clip(CircleShape)
            .background(AppTheme.colors.soft)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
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

/** The most the stepper gives: four hours, the longest grant the history still reads as a length. */
private const val GIVE_MOST = 240
private val GIVE_CHIPS = listOf(15, 30, 60)
private const val NUMBER_MS = 160
private const val STEP_OFF = 0.4f
private val FIGURE_MOST = 230.dp
private val FIGURE_LEAST = 90.dp

/** The app's icon beside the figure, as a part of the figure's width. */
private const val APP_OF_FIGURE = 0.3f
