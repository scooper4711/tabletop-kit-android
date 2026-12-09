package io.github.scooper4711.tabletopkit.skins

import kotlin.math.max
import kotlin.math.min

/** How a piece fits a view: how many of its pixels go to a point, and how much of each edge keeps its proportions. */
data class SkinSlice(
    /** The image's scale: pixels per point. */
    val scale: Double,
    /** The caps at the sides (width) and at the top and bottom (height), in points. */
    val caps: SkinSize,
) {
    companion object {
        /** The slice of a [piece], sized in pixels, drawn by [layer] in a [view] sized in points. */
        fun of(piece: SkinSize, view: SkinSize, layer: SkinLayer): SkinSlice {
            val shortSide = min(piece.width, piece.height)
            val capPixels = SkinSize(shortSide * layer.caps.horizontal, shortSide * layer.caps.vertical)
            // Points per pixel: as tall as the view or the layer allows, and no larger than its corners fit.
            val tall = min(view.height, layer.tallest) / max(piece.height, 1.0)
            val corners = min(fit(capPixels.width, view.width), fit(capPixels.height, view.height))
            val points = max(min(tall, corners), 0.001)
            return SkinSlice(1 / points, SkinSize(capPixels.width * points, capPixels.height * points))
        }

        /** The scale at which two caps leave a little of a length between them. */
        private fun fit(cap: Double, length: Double): Double =
            if (cap > 0) length * 0.49 / cap else Double.POSITIVE_INFINITY
    }
}
