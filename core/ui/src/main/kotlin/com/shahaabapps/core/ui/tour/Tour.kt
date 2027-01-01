package com.shahaabapps.core.ui.tour

import android.view.View
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One stop on a coach-mark tour: the control [target] (a [tourTarget] id) on
 * [screen] (a key the host's [TourNavigator] understands; null = wherever the
 * tour already is), with a short [title] and a 1–2 sentence [text].
 * [scene] names a UI state the screen opens for this step (a sheet, a mode),
 * see [TourScene].
 */
@Immutable
data class TourStep(
    val id: String,
    val screen: String?,
    val target: String,
    val title: String,
    val text: String,
    val scene: String? = null,
)

/** What the tour's card says: [step], the [index]th of [count]. */
@Immutable
data class Shown(val step: TourStep, val index: Int, val count: Int)

/** How a tour ended. [FinalLink] is the extra link on the last step (e.g. "Read the full guide"). */
enum class TourExit { Done, Skipped, FinalLink }

/** Lets the tour move between screens. Keys are the host's own (e.g. "overview", "settings"). */
interface TourNavigator {
    fun isOn(screen: String): Boolean
    fun open(screen: String)
}

/** Scrolls a screen page by page until [found] is true (registered by [TourScroller]). */
typealias TourSeeker = suspend (found: () -> Boolean) -> Unit

/** The tour in progress, if any. Null outside a [TourHost]'s provider (tour modifiers then do nothing). */
val LocalTour = staticCompositionLocalOf<TourController?> { null }

/**
 * Holds the ordered steps, the current one, and where every tagged control is
 * on screen. Buttons call [next] / [back] / [skip]; [TourHost] does the moving
 * (navigate, open the scene, scroll the target into view) in between.
 */
@Stable
class TourController {
    var steps by mutableStateOf<List<TourStep>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set

    /** True once the current step's target is on screen; false while moving between steps. */
    var ready by mutableStateOf(false)
        private set

    /**
     * The step the card shows: the last one whose control was found. It stays up while the tour is on its
     * way to the next, so the card never goes away between two steps.
     */
    var shown by mutableStateOf<Shown?>(null)
        private set

    /** The scene screens should show for the current step (see [TourScene]). */
    var scene by mutableStateOf<String?>(null)
        private set

    /** Optional link on the last step's bubble (e.g. "Read the full guide"). */
    var finalLink by mutableStateOf<String?>(null)
        private set

    val active: Boolean get() = steps.isNotEmpty()
    val current: TourStep? get() = steps.getOrNull(index)

    // Screen-space bounds of every tagged control that's currently laid out.
    internal val bounds = mutableStateMapOf<String, Rect>()
    private val targets = HashMap<String, TargetEntry>()
    internal val seekers = ArrayList<TourSeeker>()
    internal val scanners = ArrayList<suspend () -> Unit>()

    // Ids that attached while a scan ran (see [scan]); null outside it.
    private var seen: MutableSet<String>? = null
    private var scanPending = false

    // What each screen turned out to hold, looked through once: a step that is not there is passed over at once.
    private val holds = HashMap<String, Set<String>>()

    // Full-screen layers (sheets, menus) stacked over the shell; the top one draws.
    internal val layers = mutableStateListOf<Any>()

    private data class Request(val index: Int, val direction: Int, val serial: Long)
    private var request by mutableStateOf<Request?>(null)
    private var serial = 0L
    private var onEnd: ((TourExit) -> Unit)? = null

    fun start(steps: List<TourStep>, finalLink: String? = null, onEnd: (TourExit) -> Unit = {}) {
        if (steps.isEmpty()) return
        this.steps = steps
        this.finalLink = finalLink
        this.onEnd = onEnd
        index = 0
        ready = false
        shown = null
        holds.clear()
        scanPending = true
        move(0, 1)
    }

    /** On to the next step. Not while the tour is still on its way to one: a second tap would skip it unseen. */
    fun next() {
        if (!active || !ready) return
        if (index >= steps.lastIndex) end(TourExit.Done) else move(index + 1, 1)
    }

    /** Back a step; on the first step it leaves the tour. */
    fun back() {
        if (!active) return
        if (index == 0) end(TourExit.Skipped) else move(index - 1, -1)
    }

    fun skip() = end(TourExit.Skipped)

    fun end(exit: TourExit) {
        if (!active) return
        val callback = onEnd
        onEnd = null
        request = null
        ready = false
        shown = null
        holds.clear()
        scanPending = false
        seen = null
        scene = null
        steps = emptyList()
        callback?.invoke(exit)
    }

    private fun move(to: Int, direction: Int) {
        ready = false
        request = Request(to, direction, ++serial)
    }

    /** Runs moves as they're requested; a newer request (fast taps) cancels the one in flight. */
    internal suspend fun drive(navigator: () -> TourNavigator) {
        snapshotFlow { request }.collectLatest { req -> if (req != null) settle(req, navigator()) }
    }

    // Finds the requested step's target. A step whose control never shows up
    // (e.g. a card that needs data the child hasn't sent yet) is dropped from the
    // tour, so the "N/M" counter has no gaps; the move carries on in the same
    // direction. If the steps after the last one shown all turn out missing, that
    // step comes back as the last one, with "Done".
    private suspend fun settle(req: Request, nav: TourNavigator) {
        if (scanPending) {
            scanPending = false
            prune(nav)
            if (!active) return
        }
        var i = req.index
        var direction = req.direction
        while (active) {
            if (i < 0) { i = 0; direction = 1 }
            if (i > steps.lastIndex) {
                // Ran off the end: show the last remaining step (now with "Done").
                if (steps.isEmpty() || req.index == 0) { end(TourExit.Done); return }
                i = steps.lastIndex
                direction = -1
            }
            val step = steps[i]
            index = i
            if (reach(step, nav)) {
                shown = Shown(step, i, steps.size)
                ready = true
                return
            }
            // The last one left: ended while it still counts as running, or whoever started it never hears.
            if (steps.size == 1) { end(TourExit.Done); return }
            steps = steps.filterIndexed { n, _ -> n != i }
            // Forward: the next step has moved into slot i. Back: step to the one before.
            if (direction < 0) i--
        }
    }

    /** Opens the step's screen and scene and brings its control into view; false when it is not there. */
    private suspend fun reach(step: TourStep, nav: TourNavigator): Boolean {
        val newScene = step.scene != null && step.scene != scene
        scene = step.scene
        val opening = step.screen?.let { !nav.isOn(it) } == true
        if (!opening && knownMissing(step)) return false
        if (opening) nav.open(step.screen.orEmpty())
        val limit = when {
            opening -> OPENING_TIMEOUT_MS
            newScene -> SCENE_TIMEOUT_MS
            else -> LOCATE_TIMEOUT_MS
        }
        return withTimeoutOrNull(LONGEST_MS) { locate(step, limit) } == true
    }

    /** The step's screen was looked through and does not have its control, which has not come since either. */
    private fun knownMissing(step: TourStep): Boolean {
        val screen = step.screen ?: return false
        return step.scene == null && step.target !in targets && holds[screen]?.contains(step.target) == false
    }

    // Before the first step: looks once through the opening screen's list and drops
    // that screen's steps whose control isn't there at all, so the counter's total
    // is right from "1/N" and the last step shown says "Done". Steps that need a
    // scene (a sheet, a mode) or another screen are left for [settle] to check.
    private suspend fun prune(nav: TourNavigator) {
        val home = steps.first().screen
        if (home != null && !nav.isOn(home)) {
            nav.open(home)
            delay(SCAN_SETTLE_MS)
        }
        val found = scan()
        var screen = home
        val kept = steps.filter { step ->
            screen = step.screen ?: screen
            step.scene != null || screen != home || step.target in found
        }
        // Nothing of this screen showed up: likely still loading, so keep them all.
        if (kept.isNotEmpty() && kept.any { it.target in found }) steps = kept
        if (home != null) remember(home, found)
    }

    /** Pages once through the list on screen, and says which controls there are. */
    private suspend fun scan(): Set<String> = seenWhile { scanners.lastOrNull()?.invoke() }

    /** The controls that are there now, and those that come up during [paging]. */
    private suspend fun seenWhile(paging: suspend () -> Unit): Set<String> {
        val found = HashSet(targets.keys)
        seen = found
        try {
            paging()
        } finally {
            seen = null
        }
        return found
    }

    /** Keeps what a look through all of [screen] [found]. A screen showing none of its steps is likely still loading: it is not judged. */
    private fun remember(screen: String, found: Set<String>): Boolean {
        val judged = steps.any { it.screen == screen && it.scene == null && it.target in found }
        if (judged) holds[screen] = found
        return judged
    }

    private fun visible(id: String): Rect? = bounds[id]?.takeIf { it.width > 1f && it.height > 1f }

    /**
     * Waits for the step's control and brings it into view; false when it has not come after [limit]
     * milliseconds of waiting (looking down the list is not waiting), or its screen turns out not to have it.
     */
    private suspend fun locate(step: TourStep, limit: Long): Boolean {
        val id = step.target
        var since = withFrameMillis { it }
        var revealed = false
        var sought = false
        var last: Rect? = null
        while (true) {
            val waited = withFrameMillis { it } - since
            val entry = targets[id]
            val now = visible(id)
            if (entry != null && !revealed) {
                revealed = true
                entry.reveal()
            } else if (entry != null && now != null) {
                // Wait for it to stop moving (a sheet sliding in, a list settling).
                if (now == last) return true
                last = now
            } else if (!sought && waited >= SEEK_AFTER_MS && bounds[id] == null) {
                sought = true
                if (!seek(step)) return false
                revealed = false
                since = withFrameMillis { it }
            } else if (waited >= limit) {
                return false
            }
        }
    }

    /**
     * Looks for the step's control further down a lazy list, where it is either not composed or only
     * prefetched (composed but never placed, so it can't scroll itself into view). When it is not there the
     * whole list has been looked through, and the screen's other missing steps are then known at once.
     */
    private suspend fun seek(step: TourStep): Boolean {
        val seeker = seekers.lastOrNull() ?: return true
        val found = seenWhile { seeker { visible(step.target) != null } }
        if (visible(step.target) != null || step.scene != null) return true
        val screen = step.screen ?: return true
        return !remember(screen, found)
    }

    internal fun attach(id: String, entry: TargetEntry) {
        targets[id] = entry
        seen?.add(id)
    }

    internal fun detach(id: String, entry: TargetEntry) {
        if (targets[id] === entry) {
            targets.remove(id)
            bounds.remove(id)
        }
    }

    internal fun report(id: String, entry: TargetEntry, rect: Rect) {
        if (targets[id] === entry && bounds[id] != rect) bounds[id] = rect
    }

    private companion object {
        /** How long a control may take: on a page already open, on one that has just been opened, in a sheet. */
        const val LOCATE_TIMEOUT_MS = 500L
        const val OPENING_TIMEOUT_MS = 2_500L
        const val SCENE_TIMEOUT_MS = 1_600L

        /** No step takes longer than this, looking down a long list included. */
        const val LONGEST_MS = 8_000L
        const val SCAN_SETTLE_MS = 250L
        const val SEEK_AFTER_MS = 220L
    }
}

internal class TargetEntry(val reveal: suspend () -> Unit)

/** Top-left of this view's window on screen, so bounds from any window (sheet, menu) line up. */
internal fun View.windowOrigin(): Offset {
    val loc = IntArray(2)
    rootView.getLocationOnScreen(loc)
    return Offset(loc[0].toFloat(), loc[1].toFloat())
}

/**
 * Marks a control the tour can spotlight: records its on-screen bounds and lets
 * the tour scroll it into view. Does nothing outside a [LocalTour] provider.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tourTarget(id: String): Modifier = composed {
    val tour = LocalTour.current ?: return@composed Modifier
    val requester = remember { BringIntoViewRequester() }
    val view = LocalView.current
    val room = with(LocalDensity.current) { REVEAL_ROOM.toPx() }
    val size = remember { intArrayOf(0, 0) }
    val entry = remember(id) {
        TargetEntry {
            // With some room round it, clear of the clock and of the Menu button; a tall one is brought in as it is.
            val (w, h) = size
            if (h in 1..view.height / SMALL_PART) {
                requester.bringIntoView(Rect(0f, -room, w.toFloat(), h + room))
            } else {
                requester.bringIntoView()
            }
        }
    }
    DisposableEffect(tour, id, entry) {
        tour.attach(id, entry)
        onDispose { tour.detach(id, entry) }
    }
    Modifier
        .bringIntoViewRequester(requester)
        .onGloballyPositioned {
            size[0] = it.size.width
            size[1] = it.size.height
            tour.report(id, entry, it.boundsInWindow().translate(view.windowOrigin()))
        }
}

/**
 * Opens a piece of UI (a sheet, a map mode) while the tour's current step asks
 * for [name], and closes it again when the tour moves on — but only if the
 * tour opened it.
 */
@Composable
fun TourScene(name: String, show: (Boolean) -> Unit) {
    val tour = LocalTour.current ?: return
    val wanted = tour.active && tour.scene == name
    val currentShow by rememberUpdatedState(show)
    val opened = remember { booleanArrayOf(false) }
    LaunchedEffect(wanted) {
        if (wanted) {
            opened[0] = true
            currentShow(true)
        } else if (opened[0]) {
            opened[0] = false
            currentShow(false)
        }
    }
}

/** How long a lazy list gets to lay out after a scroll before the tour looks again. */
private const val SEEK_SETTLE_MS = 48L

/** The room a control gets above and below when the tour scrolls to it. */
private val REVEAL_ROOM = 96.dp

/** Only a control under a third of the screen gets that room. */
private const val SMALL_PART = 3

/** How much of the viewport each paging step scrolls. */
private const val PAGE_FRACTION = 0.75f

/** Lets the tour page through a lazy list to find a target that isn't composed yet. */
@Composable
fun TourScroller(state: LazyListState) {
    val tour = LocalTour.current ?: return
    DisposableEffect(tour, state) {
        val seeker: TourSeeker = { found ->
            // Further down first, then from the top.
            pageThrough(state, found)
            if (!found()) {
                state.scrollToItem(0)
                delay(SEEK_SETTLE_MS)
                pageThrough(state, found)
            }
        }
        // Pages through the whole list once, then puts it back where it was.
        val scanner: suspend () -> Unit = {
            val item = state.firstVisibleItemIndex
            val offset = state.firstVisibleItemScrollOffset
            state.scrollToItem(0)
            delay(SEEK_SETTLE_MS)
            pageThrough(state) { false }
            state.scrollToItem(item, offset)
            delay(SEEK_SETTLE_MS)
        }
        tour.seekers += seeker
        tour.scanners += scanner
        onDispose {
            tour.seekers -= seeker
            tour.scanners -= scanner
        }
    }
}

private suspend fun pageThrough(state: LazyListState, found: () -> Boolean) {
    while (!found() && state.canScrollForward) {
        state.scrollBy(state.layoutInfo.viewportSize.height * PAGE_FRACTION)
        delay(SEEK_SETTLE_MS)
    }
}
