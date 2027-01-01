package com.shahaabapps.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Icons of the Okiddo prototype that its icons.js draws outside the generated table
// (the Okiddo bird) or keeps in ui.js's small glyph list. Written by hand, so they
// live apart from the generated OkIcons.kt. Import them by name: `OkIcons.Bird`.

/** The Okiddo mark as an icon: a parent and a child in a hug, and a smile. Home in Okiddo Kids' menu. */
val OkIcons.Bird: ImageVector get() = bird

/** A tablet: a child's second device. */
val OkIcons.Tablet: ImageVector get() = tablet

/** A screen on its stand: a child's computer. */
val OkIcons.Computer: ImageVector get() = computer

/** Four corners: "fit everyone on the map", "draw an area". */
val OkIcons.Fit: ImageVector get() = fit

/** Three dots, one above the other: more to choose from. */
val OkIcons.More: ImageVector get() = more

/** An arrow leaving a box: opens somewhere else. */
val OkIcons.Out: ImageVector get() = out

/**
 * The design's own back arrow and row chevron: taller than the generated [OkIcons.Back]
 * and [OkIcons.Next] (15 and 14 of the 24, against 12). They turn round in a
 * right-to-left language, being named as those are.
 */
val OkIcons.BackArrow: ImageVector get() = backArrow

val OkIcons.Chevron: ImageVector get() = chevron

private val backArrow: ImageVector by lazy { okIcon("Back", Line("M15 4.5l-7.5 7.5 7.5 7.5")) }

private val chevron: ImageVector by lazy { okIcon("Next", Line("M9 5l7 7-7 7")) }

private val bird: ImageVector by lazy {
    ImageVector.Builder("Bird", SIZE.dp, SIZE.dp, SIZE, SIZE).apply {
        addPath(addPathNodes("M5.5 8.4a3.1 3.1 0 1 0 6.2 0a3.1 3.1 0 1 0 -6.2 0"), fill = SolidColor(Color.Black))
        addPath(addPathNodes("M13.9 10.2a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0 -4.2 0"), fill = SolidColor(Color.Black))
        addPath(
            addPathNodes("M4 11.8C5.5 20.6 18.5 21 20.2 12.5"),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = SMILE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}

private val tablet: ImageVector by lazy {
    okIcon(
        "Tablet",
        Soft("M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z"),
        Line("M12 18h.01"),
    )
}

private val computer: ImageVector by lazy {
    okIcon(
        "Computer",
        Soft("M4 4h16a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-9a2 2 0 0 1 2 -2z"),
        Line("M12 17v4M8 21h8"),
    )
}

private val fit: ImageVector by lazy { okIcon("Fit", Line("M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5")) }

private val more: ImageVector by lazy { okIcon("More", Line("M12 5.5v.01M12 12v.01M12 18.5v.01")) }

private val out: ImageVector by lazy { okIcon("Out", Line("M9 6h9v9M18 6L6 18")) }

private const val SIZE = 24f
private const val SMILE = 3.1f
