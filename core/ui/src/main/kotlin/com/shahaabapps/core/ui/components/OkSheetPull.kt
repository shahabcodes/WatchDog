package com.shahaabapps.core.ui.components

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp

/**
 * How an open sheet is let go. A sheet follows the finger down; it closes when it was
 * pulled [SHEET_PULL] or more, or flicked down, and otherwise stays. A tap outside closes
 * it. However it closes, it and the dim behind it are gone at once.
 */
internal class SheetPull {
    /** Where the sheet's top stands now, in pixels from the top; null before it is laid out. */
    var offset: () -> Float? = { null }

    /** How far what the sheet holds is scrolled, in pixels. */
    var scrolled: () -> Int = { 0 }

    /** [SHEET_PULL] and [SHEET_FLICK] in pixels. */
    var far = 0f
    var fast = 0f

    private var from: Float? = null
    private var scrolledFrom = 0
    private var held = false
    private var speed = 0f
    private var leftAt = 0L
    private var closed = false

    /** A finger came down on the sheet. */
    fun down() {
        from = offset()
        scrolledFrom = scrolled()
        held = true
        speed = 0f
    }

    /** The finger left, moving down at [speed] pixels a second. */
    fun up(speed: Float) {
        held = false
        this.speed = speed
        leftAt = SystemClock.uptimeMillis()
    }

    /** Whether the sheet may close now: always for a tap outside, after a pull only when it went far or fast enough. */
    fun lets(): Boolean {
        // Flung back to its top, a long sheet comes to rest well after the finger left: that is no tap
        // outside, and the speed was the list's, not the sheet's.
        val listMoved = scrolled() != scrolledFrom
        val pulling = held || SystemClock.uptimeMillis() - leftAt < if (listMoved) FLING_MS else JUST_NOW_MS
        val start = from
        val now = offset()
        if (!pulling || start == null || now == null) return true
        return now - start >= far || (speed >= fast && !listMoved)
    }

    /** Closes the sheet, once. */
    fun close(onDismiss: () -> Unit) {
        if (closed) return
        closed = true
        onDismiss()
    }
}

/** Watches every finger on the sheet without taking anything from it, so [pull] knows how the sheet was let go. */
internal fun Modifier.watchPull(pull: SheetPull): Modifier = pointerInput(pull) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(first)
        pull.down()
        var pressed = true
        while (pressed) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == first.id }
            if (change != null) tracker.addPointerInputChange(change)
            pressed = change?.pressed == true
        }
        pull.up(tracker.calculateVelocity().y)
    }
}

/** How far down a sheet is pulled before letting go closes it. */
internal val SHEET_PULL = 90.dp

/** How fast a downward flick closes a sheet that was pulled less far, in dp a second. */
internal val SHEET_FLICK = 1200.dp

/** A sheet asks to close within this long of the finger leaving it; later, the ask is a tap outside. */
private const val JUST_NOW_MS = 250L

/** The same, after what the sheet holds was flung: it can roll on this long. */
private const val FLING_MS = 1500L
