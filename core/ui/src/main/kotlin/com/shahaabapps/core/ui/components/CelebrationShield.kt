package com.shahaabapps.core.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

// The shield badge outline drawn by the celebration overlay.

/** One segment of an outline drawn on a unit grid. */
internal sealed interface OutlineStep {
    class Line(val to: Offset) : OutlineStep
    class Cubic(val c1: Offset, val c2: Offset, val to: Offset) : OutlineStep
}

/** The shield badge outline on a 108-unit grid: where it starts, then each segment. */
internal val ShieldStart = Offset(54f, 28f)
internal val ShieldOutline: List<OutlineStep> = listOf(
    OutlineStep.Cubic(Offset(49f, 28f), Offset(43f, 30f), Offset(38f, 31f)),
    OutlineStep.Cubic(Offset(34f, 32f), Offset(32.5f, 33.5f), Offset(32.5f, 38f)),
    OutlineStep.Line(Offset(32.5f, 56f)),
    OutlineStep.Cubic(Offset(32.5f, 69f), Offset(41f, 78f), Offset(54f, 83.5f)),
    OutlineStep.Cubic(Offset(67f, 78f), Offset(75.5f, 69f), Offset(75.5f, 56f)),
    OutlineStep.Line(Offset(75.5f, 38f)),
    OutlineStep.Cubic(Offset(75.5f, 33.5f), Offset(74f, 32f), Offset(70f, 31f)),
    OutlineStep.Cubic(Offset(65f, 30f), Offset(59f, 28f), Offset(54f, 28f)),
)

/** Builds the shield badge path in a [badge]-sized box, where [unit] = badge / 108. */
internal fun DrawScope.shieldPath(unit: Float, @Suppress("UNUSED_PARAMETER") scale: Float): Path = Path().apply {
    val start = ShieldStart * unit
    moveTo(start.x, start.y)
    ShieldOutline.forEach { step ->
        when (step) {
            is OutlineStep.Line -> {
                val to = step.to * unit
                lineTo(to.x, to.y)
            }
            is OutlineStep.Cubic -> {
                val c1 = step.c1 * unit
                val c2 = step.c2 * unit
                val to = step.to * unit
                cubicTo(c1.x, c1.y, c2.x, c2.y, to.x, to.y)
            }
        }
    }
    close()
}
