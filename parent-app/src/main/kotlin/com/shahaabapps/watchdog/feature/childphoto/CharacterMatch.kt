package com.shahaabapps.watchdog.feature.childphoto

import android.graphics.Bitmap
import androidx.annotation.StringRes
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.watchdog.R
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

/**
 * "Match a photo": the three characters closest to a photo of the child, by skin tone, hair colour
 * and hair length. It is the design's own small check, done here on the phone with plain arithmetic
 * on an 80 x 80 copy of the photo: no model, nothing sent anywhere, and the photo is not kept.
 * It looks at the middle of the picture for the face, so it needs a bright photo with the face there.
 */

/** A colour as red, green and blue, each 0 to 255. */
internal class Rgb(val r: Int, val g: Int, val b: Int) {
    fun distanceTo(other: Rgb): Double = distance(r - other.r.toDouble(), g - other.g.toDouble(), b - other.b.toDouble())

    /** How light it is, 0 to 255. */
    val light: Double get() = LIGHT_OF_RED * r + LIGHT_OF_GREEN * g + LIGHT_OF_BLUE * b
}

private fun distance(a: Double, b: Double, c: Double): Double = sqrt(a * a + b * b + c * c)

/**
 * What a character looks like, for the match: its [skin] tone, its [hair] colour (null where a
 * headscarf covers it) and how long the hair is, 0 short to 1 long. [label] says it for a screen reader.
 */
internal class CharacterLook(@StringRes val label: Int, val skin: Rgb, val hair: Rgb?, val hairLength: Double)

/** Each character's look: the design's own table. */
@Suppress("MagicNumber")
internal val CHARACTER_LOOKS: Map<ChildCharacter, CharacterLook> = mapOf(
    ChildCharacter.LEO to CharacterLook(R.string.pf_look_short_dark_hair, Rgb(253, 205, 167), Rgb(94, 75, 69), 0.0),
    ChildCharacter.EMMA to CharacterLook(R.string.pf_look_long_brown_hair, Rgb(253, 229, 199), Rgb(164, 105, 80), 1.0),
    ChildCharacter.NOAH to CharacterLook(R.string.pf_look_short_fair_hair, Rgb(253, 214, 179), Rgb(242, 174, 105), 0.0),
    ChildCharacter.MIA to CharacterLook(R.string.pf_look_red_bob_and_glasses, Rgb(253, 206, 179), Rgb(200, 110, 82), 0.4),
    ChildCharacter.OMAR to CharacterLook(R.string.pf_look_curly_hair_and_glasses, Rgb(226, 154, 120), Rgb(75, 69, 67), 0.0),
    ChildCharacter.OMAR_NOGLASS to CharacterLook(R.string.pf_look_curly_hair, Rgb(234, 160, 124), Rgb(73, 67, 65), 0.0),
    ChildCharacter.OMAR_SWEEP to CharacterLook(R.string.pf_look_swept_hair_and_glasses, Rgb(224, 154, 119), Rgb(72, 66, 65), 0.0),
    ChildCharacter.LINA to CharacterLook(R.string.pf_look_hair_in_two_buns, Rgb(200, 133, 101), Rgb(73, 68, 68), 0.0),
    ChildCharacter.ZAYD to CharacterLook(R.string.pf_look_very_short_hair, Rgb(159, 108, 88), Rgb(79, 75, 74), 0.0),
    ChildCharacter.SARA to CharacterLook(R.string.pf_look_headscarf, Rgb(253, 203, 164), null, 0.0),
)

/** What the check read from a photo: the skin tone, the hair colour if it found hair, and how far down the hair comes. */
internal class FaceFeatures(val skin: Rgb, val hair: Rgb?, val hairLength: Double)

/** The side, in pixels, of the small square copy of the photo that is looked at. */
internal const val MATCH_SIDE = 80

/** How many characters are offered after a match. */
internal const val MATCH_COUNT = 3

private const val LIGHT_OF_RED = 0.3
private const val LIGHT_OF_GREEN = 0.59
private const val LIGHT_OF_BLUE = 0.11

/** How far down a tall photo the square is taken from: faces sit above the middle. */
private const val SQUARE_DOWN = 0.35f

/**
 * The square of [photo] the check looks at, as [MATCH_SIDE] x [MATCH_SIDE] pixels (ARGB, row by row):
 * the middle across, a little above the middle down.
 */
internal fun matchPixels(photo: Bitmap): IntArray {
    val side = min(photo.width, photo.height)
    val left = (photo.width - side) / 2
    val top = ((photo.height - side) * SQUARE_DOWN).toInt()
    val square = Bitmap.createBitmap(photo, left, top, side, side)
    val small = Bitmap.createScaledBitmap(square, MATCH_SIDE, MATCH_SIDE, true)
    val pixels = IntArray(MATCH_SIDE * MATCH_SIDE)
    small.getPixels(pixels, 0, MATCH_SIDE, 0, 0, MATCH_SIDE, MATCH_SIDE)
    if (small !== square) small.recycle()
    if (square !== photo) square.recycle()
    return pixels
}

/** The closest [MATCH_COUNT] characters to [photo], closest first; empty when no face is seen in its middle. */
internal fun matchCharacters(photo: Bitmap): List<ChildCharacter> = closestCharacters(faceFeatures(matchPixels(photo)))

/**
 * The closest [MATCH_COUNT] characters to [features], closest first; empty for null (no face seen).
 * A character scores by how far its skin tone, hair colour and hair length are from the photo's.
 */
@Suppress("MagicNumber")
internal fun closestCharacters(features: FaceFeatures?): List<ChildCharacter> {
    if (features == null) return emptyList()
    val seen = features.hair
    // Hair that is blue, green or near white is cloth: a scarf or a hat.
    val cloth = seen != null && (seen.b > seen.r + 8 || seen.g > seen.r + 8 || minOf(seen.r, seen.g, seen.b) > 200)
    return ChildCharacter.inPickerOrder
        .mapNotNull { character -> CHARACTER_LOOKS[character]?.let { character to it } }
        .map { (character, look) ->
            val hair = look.hair
            val hairApart = when {
                hair != null && seen != null -> hair.distanceTo(seen) * 0.5
                hair != null -> 30.0
                cloth -> 0.0
                else -> 130.0
            }
            val lengthApart = abs(look.hairLength - min(1.0, features.hairLength)) * 50
            character to look.skin.distanceTo(features.skin) * 0.9 + hairApart + lengthApart
        }
        .sortedBy { it.second }
        .take(MATCH_COUNT)
        .map { it.first }
}

/**
 * Reads a face from [pixels], a square of [side] x [side] ARGB pixels: the skin tone from the middle,
 * then the hair above the forehead and how far it comes down beside the cheeks. Null when the middle
 * of the picture is not skin, which is what "I can't see a face there" means.
 *
 * The numbers are the design's, tuned on its 80 pixel square ([MATCH_SIDE]): use that size.
 */
@Suppress("MagicNumber", "CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth", "ReturnCount")
internal fun faceFeatures(pixels: IntArray, side: Int = MATCH_SIDE): FaceFeatures? {
    val n = side
    fun at(x: Int, y: Int): Rgb {
        val p = pixels[y * n + x]
        return Rgb(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
    }
    fun part(of: Double): Int = (n * of).toInt()

    // The middle of the face gives the skin tone.
    var skinPixels = ArrayList<Rgb>()
    for (y in part(0.36) until rowsUpTo(n * 0.6)) {
        for (x in part(0.4) until rowsUpTo(n * 0.6)) {
            val p = at(x, y)
            if (isSkin(p)) skinPixels.add(p)
        }
    }
    if (skinPixels.size < 40) return null
    var skin = middleColour(skinPixels)
    skinPixels = ArrayList(skinPixels.filter { it.distanceTo(skin) < 46 })
    if (skinPixels.size > 20) skin = middleColour(skinPixels)

    // The same skin, lighter or darker: in shade or in light.
    fun isFace(p: Rgb): Boolean {
        val k = p.light / maxOf(20.0, skin.light)
        return k > 0.6 && k < 1.45 && distance(p.r / k - skin.r, p.g / k - skin.g, p.b / k - skin.b) < 24
    }

    // Up from the middle to where the forehead ends.
    val middle = n / 2
    var top = part(0.46)
    var gap = 0
    var y = top
    while (y > 1) {
        val across = (middle - 5..middle + 5).count { isFace(at(it, y)) }
        if (across >= 6) {
            top = y
            gap = 0
        } else if (++gap > 4) {
            break
        }
        y--
    }

    // Out from the middle to each edge of the face.
    var left = middle
    var right = middle
    val row = part(0.5)
    for (step in intArrayOf(-1, 1)) {
        var miss = 0
        var x = middle
        while (x > 1 && x < n - 2) {
            if (isFace(at(x, row)) || isFace(at(x, row + 3))) {
                if (step < 0) left = x else right = x
                miss = 0
            } else if (++miss > 7) {
                break
            }
            x += step
        }
    }

    // What is behind the head, from the corners; hair is what is above the forehead and is neither that nor skin.
    val behind = listOf(at(1, 1), at(n - 2, 1), at(1, part(0.3)), at(n - 2, part(0.3)))
    fun isBehind(p: Rgb): Boolean = behind.any { p.distanceTo(it) < 26 }
    val hairPixels = ArrayList<Rgb>()
    for (hy in maxOf(0, top - 8) until top - 1) {
        for (hx in middle - 9..middle + 9) {
            val p = at(hx, hy)
            if (!isBehind(p) && !isFace(p)) hairPixels.add(p)
        }
    }
    val hair = if (hairPixels.size > 14) middleColour(hairPixels) else null

    // Long hair comes down beside the cheeks.
    var looked = 0
    var found = 0
    if (hair != null) {
        for (hy in part(0.56) until rowsUpTo(n * 0.72)) {
            for (hx in intArrayOf(left - 6, left - 4, left - 2, right + 2, right + 4, right + 6)) {
                if (hx < 0 || hx >= n) continue
                looked++
                val p = at(hx, hy)
                if (!isBehind(p) && p.distanceTo(hair) < 58) found++
            }
        }
    }
    return FaceFeatures(skin, hair, if (looked > 0) found.toDouble() / looked else 0.0)
}

/** The first whole number that is not below [limit]: a loop "while below limit" ends there. */
private fun rowsUpTo(limit: Double): Int = ceil(limit).toInt()

/** Skin, by the usual test on a colour's blue and red difference. */
@Suppress("MagicNumber")
private fun isSkin(p: Rgb): Boolean {
    val cb = 128 - 0.169 * p.r - 0.331 * p.g + 0.5 * p.b
    val cr = 128 + 0.5 * p.r - 0.419 * p.g - 0.081 * p.b
    return cr > 134 && cr < 180 && cb > 72 && cb < 130 && p.r > p.g && p.r > 46
}

/** The colour in the middle of [colours]: the middle red, the middle green and the middle blue. */
private fun middleColour(colours: List<Rgb>): Rgb {
    fun middle(of: (Rgb) -> Int): Int = colours.map(of).sorted()[colours.size / 2]
    return Rgb(middle { it.r }, middle { it.g }, middle { it.b })
}
