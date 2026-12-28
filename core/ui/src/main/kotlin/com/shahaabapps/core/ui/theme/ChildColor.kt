package com.shahaabapps.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The colour that follows one child everywhere: their card, their pin on the
 * map, their rules and notices. A card runs from [from] towards [to]; [ink] is
 * text and icons on it. The dark values keep the hue on a navy page.
 */
@Immutable
enum class ChildColor(
    private val fromLight: Color,
    private val toLight: Color,
    private val inkLight: Color,
    private val fromDark: Color,
    private val toDark: Color,
    private val inkDark: Color,
) {
    BLUE(Color(0xFFDCEBFF), Color(0xFFA9D0FF), Color(0xFF1B5BE0), Color(0xFF1F3F86), Color(0xFF17306A), Color(0xFFA9CCFF)),
    CORAL(Color(0xFFFFE9E1), Color(0xFFFFC3B5), Color(0xFFC93A28), Color(0xFF7A2B2B), Color(0xFF5E2028), Color(0xFFFFB9AC)),
    GREEN(Color(0xFFDDF8EE), Color(0xFF9CE5CB), Color(0xFF0A7F5E), Color(0xFF155C4C), Color(0xFF10463F), Color(0xFF8FE3C6)),
    VIOLET(Color(0xFFEFEBFF), Color(0xFFCDC2FF), Color(0xFF5B45DB), Color(0xFF41358F), Color(0xFF30286F), Color(0xFFC9BEFF)),
    YELLOW(Color(0xFFFFF4D3), Color(0xFFFFDD8C), Color(0xFF8F6200), Color(0xFF6A5218), Color(0xFF503E16), Color(0xFFFFD978)),
    PINK(Color(0xFFFFE7F1), Color(0xFFFFBFD9), Color(0xFFC22A6B), Color(0xFF7A2A52), Color(0xFF5E2042), Color(0xFFFFB3D2)),
    ;

    fun from(dark: Boolean): Color = if (dark) fromDark else fromLight
    fun to(dark: Boolean): Color = if (dark) toDark else toLight
    fun ink(dark: Boolean): Color = if (dark) inkDark else inkLight

    /** The card's fill, top to bottom. */
    fun brush(dark: Boolean): Brush = Brush.verticalGradient(listOf(from(dark), to(dark)))

    companion object {
        /** The colour of the child at [index] in the family, in the order they were added. */
        fun at(index: Int): ChildColor = entries[(index % entries.size + entries.size) % entries.size]
    }
}

/**
 * Each child's colour, by the key their avatar is given (the kid key). The app
 * provides it at its root from the family's order, so two children never share
 * a colour until there are more than six.
 */
val LocalChildColors = staticCompositionLocalOf<Map<String, ChildColor>> { emptyMap() }

/** The colour of the child with [key]; blue until the family has loaded. */
@Composable
fun childColorOf(key: String): ChildColor = LocalChildColors.current[key] ?: ChildColor.BLUE
