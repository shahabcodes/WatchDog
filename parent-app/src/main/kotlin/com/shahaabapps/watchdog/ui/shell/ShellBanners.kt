package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.RiseEasing
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.inkOn
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.Arrival
import com.shahaabapps.watchdog.feature.alerts.ArrivalsViewModel
import com.shahaabapps.watchdog.feature.alerts.HistoryKid
import com.shahaabapps.watchdog.feature.alerts.bannerShows
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** The sign-in stopped working: say so, instead of "Syncing…" forever. */
@Composable
internal fun SignedOutBanner(onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    val ink = inkOn(AppTheme.colors.destructive)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = Spacing.lg)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.destructive)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Text(
            str(R.string.p_youve_been_signed_out_sign_in),
            color = ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSignIn) {
            Text(str(R.string.p_sign_in), color = ink, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Tells the parent when changes haven't reached the child's phone yet: right after
 * an offline save, "Saved – will reach Emma's phone when you're back online",
 * then a small "Waiting to sync"; "Syncing…" once back online, then "Synced".
 *
 * A small navy note with its own mark for each state: the cloud only while
 * there is no connection, moving arcs while sending, a tick when done.
 */
@Composable
internal fun SyncPill(pending: Boolean, online: Boolean, childName: String, modifier: Modifier = Modifier) {
    var justSaved by remember { mutableStateOf(false) }
    var justSynced by remember { mutableStateOf(false) }
    var wasPending by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        if (pending && !wasPending) {
            justSynced = false
            justSaved = true
            wasPending = true
            delay(5_000)
            justSaved = false
        } else if (!pending && wasPending) {
            wasPending = false
            justSaved = false
            justSynced = true
            delay(SYNCED_SHOWN_MS)
            justSynced = false
        }
    }
    val who = childName.ifBlank { str(R.string.pc_your_child_lower) }
    val text = when {
        pending && justSaved && !online -> str(R.string.p_saved_will_reach_x_s_phone_when, who)
        pending && online -> str(R.string.p_syncing)
        pending -> str(R.string.p_waiting_to_sync)
        // wasPending covers the one frame before the effect above sets justSynced:
        // without it the chip began to leave, then came back as "Synced".
        justSynced || wasPending -> str(R.string.p_synced)
        else -> null
    }
    // The last words stay while the chip fades out, instead of it emptying first.
    var shown by remember { mutableStateOf("") }
    if (text != null) shown = text
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        val shape = RoundedCornerShape(18.dp)
        val moving = !rememberReducedMotion()
        val mark = when {
            pending && online -> SyncMark.Sending
            pending -> SyncMark.Waiting
            else -> SyncMark.Done
        }
        // The outline turns green with the tick, then the chip leaves.
        val outline by animateColorAsState(
            if (mark == SyncMark.Done) AppTheme.colors.success.copy(alpha = 0.55f) else NOTE_FILL,
            tween(MARK_MS),
            label = "syncOutline",
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = Spacing.lg)
                .widthIn(max = 330.dp)
                .shadow(6.dp, shape)
                .clip(shape)
                .background(NOTE_FILL)
                .syncSweep(NOTE_MARK, on = moving && mark == SyncMark.Sending)
                .border(1.dp, outline, shape)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .animateContentSize()
                .padding(start = 10.dp, end = 15.dp, top = 8.dp, bottom = 8.dp),
        ) {
            // Arcs, cloud and tick swap with a short cross-fade, so "Syncing"
            // visibly turns into "Synced".
            AnimatedContent(
                targetState = mark,
                transitionSpec = {
                    (fadeIn(tween(MARK_MS)) + scaleIn(tween(MARK_MS), initialScale = 0.4f)) togetherWith
                        fadeOut(tween(MARK_MS))
                },
                contentAlignment = Alignment.Center,
                label = "syncMark",
            ) { now ->
                when (now) {
                    SyncMark.Sending -> SyncingArcs(NOTE_MARK, moving)
                    SyncMark.Waiting -> Icon(
                        OkIcons.Cloud,
                        contentDescription = null,
                        tint = NOTE_MARK,
                        modifier = Modifier.size(24.dp),
                    )
                    SyncMark.Done -> SyncedTick(AppTheme.colors.success, moving)
                }
            }
            Text(
                // The dots are drawn moving beside the word while it is sending.
                if (mark == SyncMark.Sending) shown.removeSuffix("…") else shown,
                color = Color.White,
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 9.dp),
            )
            if (mark == SyncMark.Sending) {
                SyncingDots(Color.White, moving, Modifier.padding(start = 2.dp))
            }
        }
    }
}

private enum class SyncMark { Sending, Waiting, Done }

private val NOTE_FILL = Color(0xFF14213D)
private val NOTE_MARK = Color(0xFF8FB4FF)
private const val SYNCED_SHOWN_MS = 1_500L
private const val MARK_MS = 220

/** Where the banner for something that just arrived may show, and where a tap on it leads. */
internal class ArrivalPlace(
    /** The Inbox is open: what arrives is on its list already. */
    val onInbox: Boolean,
    /** The ask whose own page is open, if one is. */
    val askOnScreen: String?,
    /** Something else has the screen (the walk-through): nothing is shown over it. */
    val quiet: Boolean,
    /** Opens the ask's own page, or the Inbox for an alert. */
    val open: (Arrival) -> Unit,
)

/**
 * Says what arrives while the app is open: an ask, or a closed app a child tried. The banner
 * comes down from the top of whatever page is open, stays for [BANNER_STAYS_MS], and leaves by
 * itself, on a swipe up, or when it is tapped. What was waiting when the app came on screen
 * shows no banner: it is on Home and in the Inbox.
 */
@Composable
internal fun BoxScope.ArrivalBannerHost(family: List<HistoryKid>, place: ArrivalPlace, viewModel: ArrivalsViewModel = hiltViewModel()) {
    var shown by remember { mutableStateOf<Arrival?>(null) }
    val here by rememberUpdatedState(place)
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, family, owner) {
        // Watched only while the app is on screen, and from the start each time it comes back.
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.news(family).collect { news ->
                val next = news.arrivals.firstOrNull { !here.quiet && bannerShows(it.requestId, here.onInbox, here.askOnScreen) }
                val asked = shown?.requestId
                if (next != null) {
                    shown = next
                } else if (asked != null && asked !in news.waitingAsks) {
                    // Answered while its banner was up.
                    shown = null
                }
            }
        }
    }
    // Opening the Inbox, or the ask's own page, takes its banner away.
    LaunchedEffect(place.onInbox, place.askOnScreen, place.quiet) {
        val now = shown
        if (now != null && (place.quiet || !bannerShows(now.requestId, place.onInbox, place.askOnScreen))) shown = null
    }
    LaunchedEffect(shown?.id) {
        if (shown != null) {
            delay(BANNER_STAYS_MS)
            shown = null
        }
    }
    ArrivalBanner(
        arrival = shown,
        onOpen = {
            shown = null
            here.open(it)
        },
        onDismiss = { shown = null },
        modifier = Modifier.align(Alignment.TopCenter),
    )
}

/** The banner itself: it slides down from the top edge and back up; with reduced motion it only fades. */
@Composable
private fun ArrivalBanner(arrival: Arrival?, onOpen: (Arrival) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    // The last words stay while the banner leaves.
    var drawn by remember { mutableStateOf<Arrival?>(null) }
    if (arrival != null) drawn = arrival
    val still = rememberReducedMotion()
    AnimatedVisibility(
        visible = arrival != null,
        enter = if (still) {
            fadeIn(tween(BANNER_MS))
        } else {
            slideInVertically(tween(BANNER_MS, easing = RiseEasing)) { -it } + fadeIn(tween(BANNER_MS))
        },
        exit = if (still) fadeOut(tween(BANNER_MS)) else slideOutVertically(tween(BANNER_MS)) { -it } + fadeOut(tween(BANNER_MS)),
        modifier = modifier,
    ) {
        drawn?.let { BannerCard(it, onOpen, onDismiss) }
    }
}

/** The child's face, what happened in bold and the ask or the reason under it. A tap opens it; a swipe up sends it away. */
@Composable
private fun BannerCard(arrival: Arrival, onOpen: (Arrival) -> Unit, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    // How far the banner has been pushed up, in pixels (never down).
    var pulled by remember(arrival.id) { mutableFloatStateOf(0f) }
    val away = with(LocalDensity.current) { BANNER_SWIPE.toPx() }
    val close = str(R.string.p_close)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .statusBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 16.dp)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .offset { IntOffset(0, pulled.roundToInt()) }
            .shadow(12.dp, shape)
            .clip(shape)
            .background(AppTheme.colors.card)
            .draggable(
                state = rememberDraggableState { delta -> pulled = (pulled + delta).coerceAtMost(0f) },
                orientation = Orientation.Vertical,
                onDragStopped = {
                    if (pulled < -away) {
                        onDismiss()
                    } else {
                        pulled = 0f
                    }
                },
            )
            .clickable(onClickLabel = str(R.string.qa_open_it), role = Role.Button) { onOpen(arrival) }
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                customActions = listOf(CustomAccessibilityAction(close) { onDismiss(); true })
            }
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        ChildFace(arrival.name, arrival.childKey, size = 42.dp)
        Column(Modifier.weight(1f)) {
            Text(
                arrival.title,
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (arrival.line.isNotBlank()) {
                Text(
                    arrival.line,
                    style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                    color = AppTheme.colors.secondaryLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The banner's slide in and out, how long it stays, and how far up a swipe sends it away. */
private const val BANNER_MS = 260
private const val BANNER_STAYS_MS = 5_200L
private val BANNER_SWIPE = 24.dp
