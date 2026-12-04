package com.shahaabapps.shield.enforcement

import com.shahaabapps.shield.enforcement.WindowGuard.Mode

/**
 * How each app window is shown, from its size against the display's. Pure
 * geometry, kept free of Android types so it can be unit-tested.
 *
 * Full screen: covers (nearly) the whole display. PiP: the window says so.
 * Split: partial windows that span the display's width or height, when the
 * split divider is showing or two of them sit side by side. Anything else
 * smaller than the display is a pop-up (freeform).
 */
internal object WindowClassifier {
    /** A window this close to the display's size counts as full screen (bars aside). */
    const val FULL_FRACTION_W = 0.9f
    const val FULL_FRACTION_H = 0.8f

    /** One app window's size, and whether it says it's picture-in-picture. */
    data class Shape(val width: Int, val height: Int, val pip: Boolean)

    /** The mode of each of [windows], in order. */
    fun classify(windows: List<Shape>, dividerShowing: Boolean, displayWidth: Int, displayHeight: Int): List<Mode> {
        fun spansWidth(s: Shape) = s.width >= displayWidth * FULL_FRACTION_W
        fun spansHeight(s: Shape) = s.height >= displayHeight * FULL_FRACTION_H
        val partial = windows.filter { !it.pip && !(spansWidth(it) && spansHeight(it)) }
        val spanning = partial.filter { spansWidth(it) || spansHeight(it) }
        val splitOn = dividerShowing || spanning.size >= 2
        return windows.map {
            when {
                it.pip -> Mode.PIP
                spansWidth(it) && spansHeight(it) -> Mode.FULLSCREEN
                splitOn && (spansWidth(it) || spansHeight(it)) -> Mode.SPLIT
                else -> Mode.POPUP
            }
        }
    }
}
