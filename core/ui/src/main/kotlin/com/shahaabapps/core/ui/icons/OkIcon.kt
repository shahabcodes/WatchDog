package com.shahaabapps.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** One shape of an icon, as SVG path data. */
internal sealed class IconPart(val path: String)

/** A stroked line. */
internal class Line(path: String) : IconPart(path)

/** A stroked outline with a faint fill of the same colour: the icon's one soft shape. */
internal class Soft(path: String) : IconPart(path)

/** A filled shape with no outline. */
internal class Solid(path: String) : IconPart(path)

/** Builds a 24 dp icon from [parts], drawn in black so `Icon(tint = …)` colours it. */
internal fun okIcon(name: String, vararg parts: IconPart): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = SIZE.dp,
        defaultHeight = SIZE.dp,
        viewportWidth = SIZE,
        viewportHeight = SIZE,
        // Back and Next point the other way in a right-to-left language.
        autoMirror = name in MIRRORED,
    ).apply {
        parts.forEach { part ->
            addPath(
                pathData = addPathNodes(part.path),
                fill = when (part) {
                    is Soft -> SolidColor(Color.Black.copy(alpha = SOFT_FILL))
                    is Solid -> SolidColor(Color.Black)
                    is Line -> null
                },
                stroke = if (part is Solid) null else SolidColor(Color.Black),
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private val MIRRORED = setOf("Back", "Next")
private const val SIZE = 24f
private const val STROKE = 2f
private const val SOFT_FILL = 0.16f
