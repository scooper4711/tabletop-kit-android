package io.github.scooper4711.tabletopkit.skins

import kotlin.math.max
import kotlin.math.min

/** A point in points, from a view's top left corner. */
data class SkinPoint(val x: Double, val y: Double)

/** The outlines of the shapes a face cuts to, as the kit draws them. */
object SkinOutline {
    /**
     * The corners of [shape] in [rect], moved in by [inset] on every side, clockwise from the top left; empty for a
     * circle, which has none and is drawn as the ellipse in the inset rectangle.
     */
    fun corners(shape: SkinShape, rect: SkinRect, inset: Double = 0.0): List<SkinPoint> {
        val inner = inset(rect, inset)
        val fractions = when (shape) {
            SkinShape.RECTANGLE -> listOf(0.0 to 0.0, 1.0 to 0.0, 1.0 to 1.0, 0.0 to 1.0)
            SkinShape.CIRCLE -> emptyList()
            SkinShape.HEXAGON -> listOf(0.5 to 0.0, 1.0 to 0.25, 1.0 to 0.75, 0.5 to 1.0, 0.0 to 0.75, 0.0 to 0.25)
            SkinShape.PLATE -> plate(inner)
            SkinShape.BANNER -> banner(inner)
        }
        return fractions.map { (x, y) -> SkinPoint(inner.x + inner.width * x, inner.y + inner.height * y) }
    }

    /** [rect] moved in by [inset] on every side. */
    fun inset(rect: SkinRect, inset: Double): SkinRect =
        SkinRect(rect.x + inset, rect.y + inset, rect.width - 2 * inset, rect.height - 2 * inset)

    /** Points at the sides, as far out as 30% of its height and no more than 40% of its width. */
    private fun plate(rect: SkinRect): List<Pair<Double, Double>> {
        val point = min(rect.height * 0.3, rect.width * 0.4) / max(rect.width, 1.0)
        return listOf(0.0 to 0.5, point to 0.0, 1 - point to 0.0, 1.0 to 0.5, 1 - point to 1.0, point to 1.0)
    }

    /** Narrower at the bottom, by 20% of its height on each side and no more than 40% of its width. */
    private fun banner(rect: SkinRect): List<Pair<Double, Double>> {
        val slope = min(rect.height * 0.2, rect.width * 0.4) / max(rect.width, 1.0)
        return listOf(0.0 to 0.0, 1.0 to 0.0, 1 - slope to 1.0, slope to 1.0)
    }
}
