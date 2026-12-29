package com.shahaabapps.shield.feature.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.shahaabapps.core.ui.components.GrownUpFigure
import com.shahaabapps.core.ui.components.grownUpCharacterOf

/**
 * The parent a question is about, head and shoulders in a circle [size] across: the grown-up Okiddo
 * draws that parent as on their own Family page. It follows from the account id the server put on
 * the request, nothing else: no name or photo of a parent is stored, so it is a character, not a likeness.
 */
@Composable
internal fun AskingParentFace(parentUid: String, size: Dp, modifier: Modifier = Modifier) {
    val character = grownUpCharacterOf(parentUid)
    val tint = FACE_TINTS[character.ordinal % FACE_TINTS.size]
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.size(size).clip(CircleShape).background(Brush.verticalGradient(tint)),
    ) {
        GrownUpFigure(
            width = size * FIGURE_IN_CIRCLE,
            character = character,
            modifier = Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true),
        )
    }
}

/** The figure is drawn wider than its circle, so the circle shows the head and shoulders (as Okiddo's parent list does). */
private const val FIGURE_IN_CIRCLE = 1.41f

/** In the order of the grown-up characters: each one's colour on Okiddo's Family page, top to bottom. */
private val FACE_TINTS = listOf(
    listOf(Color(0xFFDDF7F1), Color(0xFFB0E9DB)),
    listOf(Color(0xFFE3E8FF), Color(0xFFC2CDFF)),
    listOf(Color(0xFFEFE9FF), Color(0xFFD9CDFF)),
)
