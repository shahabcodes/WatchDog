package com.shahaabapps.watchdog.feature.usage

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// The colour an app goes by on its page and in the day's bar, worked out from the pixels of
// its own icon, and the shades made from it. Nothing of Android here, so it can be unit tested.

/** An icon with no colour of its own (black, white or grey) goes by this. */
internal val GREY_ICON = Color(0xFF5B6780)

/** An app without an icon goes by the app's own blue, as its letter does. */
internal val NO_ICON = Color(0xFF2468EE)

private const val HUES = 12
private const val HUE_SIDES = 6
private const val CHANNEL = 0xFF
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val ALPHA_SHIFT = 24
private const val FULL = 255f
private const val SOLID = 0.5f

/** A pixel this plain or this dark says nothing about the colour. */
private const val PLAIN = 0.25f
private const val DARK = 0.2f

/** The least part of an icon that must have colour for the icon to go by it. */
private const val ENOUGH = 0.06f

/** The pixels of one hue, added up: each counts by how strong its colour is. */
private class HueSum {
    var weight = 0f
    var red = 0f
    var green = 0f
    var blue = 0f

    fun add(r: Float, g: Float, b: Float, w: Float) {
        weight += w
        red += r * w
        green += g * w
        blue += b * w
    }
}

/** The colour most of an icon is painted in, from its ARGB [pixels]: the strongest hue, averaged. */
internal fun iconColour(pixels: IntArray): Color {
    val sums = Array(HUES) { HueSum() }
    var solid = 0
    var coloured = 0
    for (pixel in pixels.filter { (it ushr ALPHA_SHIFT) / FULL >= SOLID }) {
        solid++
        val r = (pixel shr RED_SHIFT and CHANNEL) / FULL
        val g = (pixel shr GREEN_SHIFT and CHANNEL) / FULL
        val b = (pixel and CHANNEL) / FULL
        val top = maxOf(r, g, b)
        val spread = top - minOf(r, g, b)
        if (top < DARK || spread / top < PLAIN) continue
        coloured++
        sums[hueOfPixel(r, g, b, top, spread)].add(r, g, b, spread)
    }
    if (coloured == 0 || coloured < solid * ENOUGH) return GREY_ICON
    val most = sums.maxBy { it.weight }
    return Color(unit(most.red / most.weight), unit(most.green / most.weight), unit(most.blue / most.weight))
}

/** A colour's part, never a hair past its range. */
private fun unit(value: Float): Float = value.coerceIn(0f, 1f)

/** Which of the [HUES] parts of the colour wheel a pixel is in. */
private fun hueOfPixel(r: Float, g: Float, b: Float, top: Float, spread: Float): Int {
    val side = when (top) {
        r -> (g - b) / spread
        g -> 2f + (b - r) / spread
        else -> 2f + 2f + (r - g) / spread
    }
    val turn = (side + HUE_SIDES) % HUE_SIDES / HUE_SIDES
    return (turn * HUES).toInt().coerceIn(0, HUES - 1)
}

/** [part] of the way from [from] to [to], channel by channel (as the design mixes them). */
internal fun mixed(from: Color, to: Color, part: Float): Color = Color(
    red = unit(from.red + (to.red - from.red) * part),
    green = unit(from.green + (to.green - from.green) * part),
    blue = unit(from.blue + (to.blue - from.blue) * part),
)

private val NIGHT = Color(0xFF0E1730)

/** Yellow and orange go toward this instead: taken toward night they turn to mud. */
private val EMBER = Color(0xFF8A3D00)
private const val YELLOWISH = 0.45f

private fun nightFor(colour: Color): Color =
    if (colour.red >= colour.green && colour.green > colour.red * YELLOWISH && colour.blue < colour.green * YELLOWISH) EMBER else NIGHT

private const val DEEPEN_STEP = 0.02f
private const val DEEPEST = 0.7f
private const val LIGHT_OFFSET = 0.05f

/** White words are easy to read on the top of a cover, and large ones still are at its middle. */
private const val WORDS_CONTRAST = 4.7f
private const val TITLE_CONTRAST = 3f

/** [colour] taken toward night until white stands off it by [contrast]. */
internal fun deepened(colour: Color, contrast: Float = WORDS_CONTRAST): Color {
    val night = nightFor(colour)
    var deep = colour
    var part = 0f
    while ((1f + LIGHT_OFFSET) / (deep.luminance() + LIGHT_OFFSET) < contrast && part < DEEPEST) {
        part += DEEPEN_STEP
        deep = mixed(colour, night, part)
    }
    return deep
}

private const val COVER_MIDDLE = 0.55f
private const val COVER_PALE = 0.35f

/** How much of its colour the cover of a closed app keeps. */
private const val CLOSED_COLOUR = 0.35f

/** The three colours of the cover of an app that goes by [colour]: deep at the top, paler toward the foot. */
internal fun appCoverColours(colour: Color, closed: Boolean): List<Color> {
    val deep = deepened(colour)
    val cover = listOf(
        deep,
        deepened(mixed(deep, colour, COVER_MIDDLE), TITLE_CONTRAST),
        mixed(colour, Color.White, COVER_PALE),
    )
    return if (closed) cover.map { faded(it, CLOSED_COLOUR) } else cover
}

private const val RED_LIGHT = 0.2126f
private const val GREEN_LIGHT = 0.7152f
private const val BLUE_LIGHT = 0.0722f

/** [colour] with only [kept] of its colour left, just as light as before. */
private fun faded(colour: Color, kept: Float): Color {
    val grey = unit(colour.red * RED_LIGHT + colour.green * GREEN_LIGHT + colour.blue * BLUE_LIGHT)
    return mixed(Color(grey, grey, grey), colour, kept)
}
