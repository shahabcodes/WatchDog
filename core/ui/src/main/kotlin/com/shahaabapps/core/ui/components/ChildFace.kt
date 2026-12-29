package com.shahaabapps.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.childColorOf

/**
 * The 3D characters a child can be shown as when their parent has set no photo.
 * The first six wear the six child colours, in the same order.
 */
enum class ChildCharacter(@DrawableRes val picture: Int) {
    LEO(R.drawable.ok_char_leo),
    EMMA(R.drawable.ok_char_emma),
    OMAR(R.drawable.ok_char_omar),
    SARA(R.drawable.ok_char_sara),
    NOAH(R.drawable.ok_char_noah),
    LINA(R.drawable.ok_char_lina),
    ZAYD(R.drawable.ok_char_zayd),
    MIA(R.drawable.ok_char_mia),
    ;

    companion object {
        /** The character for the child at [index] in the family, going round again after the last. */
        fun at(index: Int): ChildCharacter = entries[index.mod(entries.size)]
    }
}

/** The grown-up 3D characters: the parent beside the child on the first screens of Okiddo Kids. */
enum class GrownUpCharacter(@DrawableRes val picture: Int) {
    NADIA(R.drawable.ok_grownup_nadia),
    DAD(R.drawable.ok_grownup_dad),
    GRANDPA(R.drawable.ok_grownup_grandpa),
}

/** A grown-up standing, [width] wide and as tall: drawn like a child's [ChildFigure], without the fade. */
@Composable
fun GrownUpFigure(width: Dp, modifier: Modifier = Modifier, character: GrownUpCharacter = GrownUpCharacter.NADIA) {
    Image(
        painter = painterResource(character.picture),
        contentDescription = null,
        modifier = modifier.width(width).aspectRatio(1f),
    )
}

/** Each child's character, by their key. A child missing from it is shown as the first. */
val LocalChildCharacters = compositionLocalOf<Map<String, ChildCharacter>> { emptyMap() }

@Composable
fun childCharacterOf(childKey: String): ChildCharacter = LocalChildCharacters.current[childKey] ?: ChildCharacter.LEO

/**
 * A child's face in a circle: the photo their parent chose, else their character,
 * on their own colour. [ring] adds the white edge it has on the map and in lists.
 * [ground] replaces the child's colour behind the face: on a small child card the
 * design stands it on see-through white.
 */
@Composable
fun ChildFace(
    @Suppress("UNUSED_PARAMETER") name: String,
    childKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    ring: Dp = 0.dp,
    ground: Color = Color.Unspecified,
) {
    val dark = AppTheme.colors.dark
    val color = childColorOf(childKey)
    val picture = LocalChildPhotos.current[childKey]
    val behind = if (ground != Color.Unspecified) SolidColor(ground) else Brush.radialGradient(listOf(color.from(dark), color.to(dark)))
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .size(size)
            .then(if (ring > 0.dp) Modifier.softShadow(6.dp, CircleShape).border(ring, Color.White, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(behind),
    ) {
        if (picture != null) {
            Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            // A little larger than the circle, so the head fills it and the shoulders run off the bottom.
            Image(
                painter = painterResource(childCharacterOf(childKey).picture),
                contentDescription = null,
                modifier = Modifier.requiredSize(size * CHARACTER_IN_CIRCLE).offset(y = size * CHARACTER_DROP),
            )
        }
    }
}

/**
 * A child standing on their card: their character, [width] wide, fading out at
 * the bottom when [fade] so the card's words read over it; or their photo in a
 * rounded square with a white edge. [dim] draws either a little duller and darker,
 * as the design does on a card at bedtime.
 */
@Composable
fun ChildFigure(childKey: String, width: Dp, modifier: Modifier = Modifier, fade: Boolean = true, dim: Boolean = false) {
    val picture = LocalChildPhotos.current[childKey]
    val filter = if (dim) remember { ColorFilter.colorMatrix(dimmed()) } else null
    if (picture != null) {
        val side = width * PHOTO_OF_FIGURE
        val shape = RoundedCornerShape(percent = PHOTO_CORNER)
        Box(modifier.width(width), contentAlignment = Alignment.Center) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = filter,
                modifier = Modifier.size(side).softShadow(6.dp, shape).border(4.dp, Color.White, shape).clip(shape),
            )
        }
        return
    }
    Image(
        painter = painterResource(childCharacterOf(childKey).picture),
        contentDescription = null,
        colorFilter = filter,
        modifier = modifier
            .width(width)
            .aspectRatio(1f)
            .then(
                if (!fade) Modifier else Modifier
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(FADE_FROM to Color.Black, FADE_TO to Color.Transparent),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ),
    )
}

/** The design's bedtime look: saturate(.75) brightness(.92). */
private fun dimmed(): ColorMatrix {
    val matrix = ColorMatrix().apply { setToSaturation(DIM_SATURATION) }
    matrix *= ColorMatrix().apply { setToScale(DIM_BRIGHTNESS, DIM_BRIGHTNESS, DIM_BRIGHTNESS, 1f) }
    return matrix
}

private const val DIM_SATURATION = 0.75f
private const val DIM_BRIGHTNESS = 0.92f
private const val CHARACTER_IN_CIRCLE = 1.16f
private const val CHARACTER_DROP = 0.03f
private const val PHOTO_OF_FIGURE = 0.62f
private const val PHOTO_CORNER = 32
private const val FADE_FROM = 0.62f
private const val FADE_TO = 0.88f
