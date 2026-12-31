package com.shahaabapps.watchdog.ui.shell

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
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
import androidx.navigation.NavHostController
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.inkOn
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.Arrival
import com.shahaabapps.watchdog.feature.alerts.ArrivalOpens
import com.shahaabapps.watchdog.feature.alerts.ArrivalPicture
import com.shahaabapps.watchdog.feature.alerts.ArrivalsViewModel
import com.shahaabapps.watchdog.feature.alerts.HistoryKid
import com.shahaabapps.watchdog.feature.alerts.bannerShows
import com.shahaabapps.watchdog.feature.alerts.onItsPage
import com.shahaabapps.watchdog.feature.home.HomeKid
import com.shahaabapps.watchdog.messaging.InAppNotices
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
 * there is no connection, a turning square while sending, a tick when done.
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
                .border(1.dp, outline, shape)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .animateContentSize()
                .padding(start = 10.dp, end = 15.dp, top = 8.dp, bottom = 8.dp),
        ) {
            // Square, cloud and tick swap with a short cross-fade, so "Syncing"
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
                    SyncMark.Sending -> TurningSquare(NOTE_SQUARE, moving)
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
                // "Syncing", with no dots: the turning square says it goes on.
                if (mark == SyncMark.Sending) shown.removeSuffix("…") else shown,
                color = Color.White,
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 9.dp),
            )
        }
    }
}

private enum class SyncMark { Sending, Waiting, Done }

private val NOTE_FILL = Color(0xFF14213D)
private val NOTE_MARK = Color(0xFF8FB4FF)
private val NOTE_SQUARE = Color(0xFF4FA6FF)
private const val SYNCED_SHOWN_MS = 1_500L
private const val MARK_MS = 220

/** Where the banner for something that just arrived may show, and where a tap on it leads. */
internal class ArrivalPlace(
    /** The Inbox is open: what arrives is on its list already. */
    val onInbox: Boolean,
    /** The ask whose own page is open, if one is. */
    val askOnScreen: String?,
    /** The device whose own page is open, if one is: a protection notice of it is fixed there. */
    val childPage: String?,
    /** The device the Map is open on, if it is: an arrival at a place shows there already. */
    val mapOf: String?,
    /** Something else has the screen (the walk-through): nothing is shown over it. */
    val quiet: Boolean,
    /** Opens the page the arrival belongs on, see [openArrival]. */
    val open: (Arrival) -> Unit,
) {
    /** Whether [arrival] may show over the page that is open. */
    fun shows(arrival: Arrival): Boolean = !quiet && bannerShows(
        askId = arrival.requestId,
        // A new app is not on the Inbox's list.
        onInbox = onInbox && arrival.opens != ArrivalOpens.APP,
        askOnScreen = askOnScreen,
        itsPageOpen = onItsPage(arrival.opens, arrival.phoneId, childPage, mapOf),
        urgent = arrival.urgent,
    )
}

/**
 * Where a tap on a banner leads: the ask's own page, the Inbox for a closed app or a message,
 * the Map on the child who reached or left a place or asks for help, the device's own page
 * for a protection that went off, where it is fixed, and a new app's page in the child's Apps.
 */
internal fun openArrival(arrival: Arrival, navController: NavHostController, switchTab: (String) -> Unit) {
    val ask = arrival.requestId
    when (arrival.opens) {
        ArrivalOpens.MAP -> switchTab("${Tab.MAP.route}/${arrival.phoneId}")
        ArrivalOpens.CHILD -> switchTab("${Tab.OVERVIEW.route}/${arrival.phoneId}")
        ArrivalOpens.APP ->
            switchTab("${Tab.SCREENTIME.route}/${arrival.phoneId}?app=${Uri.encode(arrival.app?.packageName.orEmpty())}")
        ArrivalOpens.ASK, ArrivalOpens.INBOX ->
            if (ask != null) {
                navController.openAsk(arrival.phoneId, ask)
            } else {
                navController.navigate("$INBOX_ROUTE/${arrival.phoneId}") { launchSingleTop = true }
            }
    }
}

/**
 * Says what arrives while the app is open: an ask, a closed app a child tried, a message home
 * or a call for help, a saved place reached or left, a new app, a protection that went off ([guards] is
 * what each device reports about its own). The banner comes down from the top of whatever page
 * is open, stays for [BANNER_STAYS_MS] (a call for help for [HELP_STAYS_MS]), and leaves by
 * itself, on a swipe up, or when it is tapped. What was waiting when the app came on screen
 * shows no banner: it is on Home and in the Inbox.
 */
@Composable
internal fun BoxScope.ArrivalBannerHost(
    family: List<HistoryKid>,
    guards: List<HomeKid>,
    place: ArrivalPlace,
    viewModel: ArrivalsViewModel = hiltViewModel(),
) {
    var shown by remember { mutableStateOf<Arrival?>(null) }
    val here by rememberUpdatedState(place)
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, guards) { viewModel.report(guards) }
    LaunchedEffect(viewModel, family, owner) {
        // Watched only while the app is on screen, and from the start each time it comes back.
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // While this watches, a push is told here: its notification makes no sound of its own.
            InAppNotices.started()
            try {
                viewModel.news(family).collect { news ->
                    val next = news.arrivals.firstOrNull { here.shows(it) }
                    val asked = shown?.requestId
                    // Nothing less than another call for help takes the place of one that is up.
                    if (next != null && (next.urgent || shown?.urgent != true)) {
                        shown = next
                    } else if (asked != null && asked !in news.waitingAsks) {
                        // Answered while its banner was up.
                        shown = null
                    }
                }
            } finally {
                InAppNotices.stopped()
            }
        }
    }
    // The walk-through holds the banner back: a notification then says it as when the app is closed.
    SideEffect { InAppNotices.quiet = place.quiet }
    // Opening the Inbox, or the page the banner would open, takes it away.
    LaunchedEffect(place.onInbox, place.askOnScreen, place.childPage, place.mapOf, place.quiet) {
        val now = shown
        if (now != null && !place.shows(now)) shown = null
    }
    LaunchedEffect(shown?.id) {
        val now = shown
        if (now != null) {
            delay(if (now.urgent) HELP_STAYS_MS else BANNER_STAYS_MS)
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

/**
 * The banner itself: it drops in from the top edge, tipped back at first and straightening as it lands, and is
 * gone at once when its time is up. With reduced motion it only fades in.
 */
@Composable
private fun ArrivalBanner(arrival: Arrival?, onOpen: (Arrival) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val now = arrival ?: return
    val still = rememberReducedMotion()
    // 0 while it is still above the page, 1 once it has landed; a new arrival drops in again.
    val landed = remember(now.id) { Animatable(0f) }
    LaunchedEffect(now.id) {
        landed.animateTo(1f, tween(if (still) BANNER_FADE_MS else BANNER_DROP_MS, easing = if (still) LinearEasing else BANNER_DROP))
    }
    Box(
        modifier.graphicsLayer {
            val left = 1f - landed.value
            if (still) {
                alpha = landed.value.coerceIn(0f, 1f)
            } else if (left != 0f) {
                transformOrigin = TransformOrigin(BANNER_MIDDLE, 0f)
                cameraDistance = BANNER_CAMERA
                translationY = -BANNER_ABOVE * size.height * left
                rotationX = BANNER_TIP * left
            }
        },
    ) {
        BannerCard(now, onOpen, onDismiss)
    }
}

/** What a banner starts with: the child's face, the new app's picture, or Okiddo's own mark as on its icon. */
@Composable
private fun BannerPicture(arrival: Arrival) {
    when (arrival.picture) {
        ArrivalPicture.FACE -> ChildFace(arrival.name, arrival.childKey, size = BANNER_PICTURE)
        ArrivalPicture.APP -> AppIcon(arrival.app?.icon, arrival.app?.label.orEmpty(), size = BANNER_PICTURE)
        ArrivalPicture.OKIDDO -> Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(BANNER_PICTURE).clip(RoundedCornerShape(10.dp)).background(OKIDDO_BLUE),
        ) {
            Image(painterResource(R.drawable.ic_okiddo_mark), contentDescription = null, modifier = Modifier.size(27.dp))
        }
    }
}

/** The picture, what happened in bold and the ask or the reason under it. A tap opens it; a swipe up sends it away. */
@Composable
private fun BannerCard(arrival: Arrival, onOpen: (Arrival) -> Unit, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    // How far the banner has been pushed up, in pixels (never down).
    var pulled by remember(arrival.id) { mutableFloatStateOf(0f) }
    val away = with(LocalDensity.current) { BANNER_SWIPE.toPx() }
    val close = str(R.string.p_close)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .statusBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 16.dp)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .offset { IntOffset(0, pulled.roundToInt()) }
            .shadow(18.dp, shape, ambientColor = BANNER_SHADE, spotColor = BANNER_SHADE)
            .clip(shape)
            // White with dark words on a light page and on a dark one: it is not part of the page under it.
            .background(Color.White)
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
            // A call for help is told at once, over whatever is being read out.
            .then(if (arrival.urgent) Modifier.border(2.dp, AppTheme.colors.destructive, shape) else Modifier)
            .semantics(mergeDescendants = true) {
                liveRegion = if (arrival.urgent) LiveRegionMode.Assertive else LiveRegionMode.Polite
                customActions = listOf(CustomAccessibilityAction(close) { onDismiss(); true })
            }
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        BannerPicture(arrival)
        Column(Modifier.weight(1f)) {
            Text(
                arrival.title,
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold),
                color = if (arrival.urgent) AppTheme.colors.destructive else BANNER_INK,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (arrival.line.isNotBlank()) {
                Text(
                    arrival.line,
                    style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                    color = BANNER_SECOND,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // The siren the Inbox draws beside "Asked for help".
        if (arrival.urgent) {
            Icon(OkIcons.Siren, contentDescription = null, tint = AppTheme.colors.destructive, modifier = Modifier.size(26.dp))
        }
    }
}

/**
 * The banner's drop: from just above the page, tipped back about its top edge, landing a little past its place.
 * Then how long it stays (a call for help longer), and how far up a swipe sends it away.
 */
private const val BANNER_DROP_MS = 400
private const val BANNER_FADE_MS = 200
private val BANNER_DROP = CubicBezierEasing(0.2f, 1.1f, 0.4f, 1f)
private const val BANNER_ABOVE = 1.1f
private const val BANNER_TIP = 50f
private const val BANNER_CAMERA = 4.4f
private const val BANNER_MIDDLE = 0.5f
private val BANNER_SHADE = Color(0xFF14213D)
private val BANNER_INK = Color(0xFF14213D)
private val BANNER_SECOND = Color(0xFF5B6780)
private const val BANNER_STAYS_MS = 5_200L
private const val HELP_STAYS_MS = 12_000L
private val BANNER_SWIPE = 24.dp
private val BANNER_PICTURE = 42.dp

/** The ground of Okiddo's own icon. */
private val OKIDDO_BLUE = Brush.linearGradient(listOf(Color(0xFF5285FF), Color(0xFF49B9FF)))
