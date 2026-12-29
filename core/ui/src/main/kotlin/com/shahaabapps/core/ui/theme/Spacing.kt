package com.shahaabapps.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing and shape tokens tuned to iOS metrics. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 32.dp

    /** Standard leading/trailing inset for grouped lists. */
    val listHorizontal = 16.dp
    val rowMinHeight = 44.dp
}

object Shapes {
    /** iOS grouped-card corner radius (Browse Safe uses flat 16–20dp cards). */
    val card = RoundedCornerShape(16.dp)
    val button = RoundedCornerShape(12.dp)
    val field = RoundedCornerShape(18.dp)

    /** A child's card on Home; [childCardSmall] when four or more share the page. */
    val childCard = RoundedCornerShape(28.dp)
    val childCardSmall = RoundedCornerShape(24.dp)

    /** A card holding a list or a notice. */
    val listCard = RoundedCornerShape(26.dp)

    /** A tile to choose or tap: a child, a length of time, a menu entry. */
    val tile = RoundedCornerShape(22.dp)

    /** The main button: 60 dp tall. */
    val mainButton = RoundedCornerShape(21.dp)

    /** A second button under or beside the main one: 54 dp tall. */
    val secondButton = RoundedCornerShape(18.dp)

    /** A sheet rising from the bottom. */
    val sheet = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
}
