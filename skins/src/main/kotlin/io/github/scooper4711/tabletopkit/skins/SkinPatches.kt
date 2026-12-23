package io.github.scooper4711.tabletopkit.skins

import kotlin.math.max
import kotlin.math.min

/** A part of a piece drawn into a part of a view: [source] in the piece's pixels, [destination] in points. */
data class SkinPatch(val source: SkinRect, val destination: SkinRect)

/**
 * Where a layer's piece goes in a view, as the kit draws it: covering the view, or sliced so its corners keep their
 * size and its edges and middle are stretched or repeated. The app draws each patch as it comes, in order.
 */
object SkinPatches {
    /** The area a [layer] draws in, around a view of [view]'s size: the view, and as far past it as it reaches. */
    fun area(view: SkinSize, layer: SkinLayer): SkinRect {
        val reach = layer.reach
        return SkinRect(
            // Subtracted from zero, not negated: no reach is 0, not -0.
            x = 0.0 - reach.sides * view.height,
            y = 0.0 - reach.top * view.height,
            width = view.width + 2 * reach.sides * view.height,
            height = view.height * (1 + reach.top + reach.bottom),
        )
    }

    /** The patches of a [piece], sized in pixels, that [layer] draws in an [area] (from [area]). */
    fun of(piece: SkinSize, area: SkinRect, layer: SkinLayer): List<SkinPatch> {
        if (piece.width <= 0 || piece.height <= 0 || area.width <= 0 || area.height <= 0) return emptyList()
        if (layer.middle == SkinLayer.Middle.COVERING) return listOf(covering(piece, area))
        val slice = SkinSlice.of(piece, SkinSize(area.width, area.height), layer)
        val columns = bands(Axis(piece.width, area.x, area.width, slice.caps.width), slice.scale)
        val rows = bands(Axis(piece.height, area.y, area.height, slice.caps.height), slice.scale)
        val isTiled = layer.middle == SkinLayer.Middle.TILED
        return rows.flatMap { row -> columns.flatMap { column -> cell(column, row, isTiled) } }
    }

    /** The whole piece scaled to cover the area, centered, with what sticks out cut off. */
    private fun covering(piece: SkinSize, area: SkinRect): SkinPatch {
        val scale = max(area.width / piece.width, area.height / piece.height)
        val width = area.width / scale
        val height = area.height / scale
        val source = SkinRect((piece.width - width) / 2, (piece.height - height) / 2, width, height)
        return SkinPatch(source, area)
    }

    /**
     * One axis cut in three: the cap at its start, the middle and the cap at its end, each as a span of the piece
     * and a span of the view. Empty spans are left out.
     */
    private fun bands(axis: Axis, scale: Double): List<Band> {
        val (pixels, start, points, cap) = axis
        val capPixels = min(cap * scale, pixels / 2)
        val capPoints = min(cap, points / 2)
        val bands = listOf(
            Band(0.0, capPixels, start, capPoints, isMiddle = false, scale),
            Band(capPixels, pixels - 2 * capPixels, start + capPoints, points - 2 * capPoints, isMiddle = true, scale),
            Band(pixels - capPixels, capPixels, start + points - capPoints, capPoints, isMiddle = false, scale),
        )
        return bands.filter { it.pixelLength > 0 && it.pointLength > 0 }
    }

    /** A cell where a column and a row cross: one patch, or the piece's middle repeated at its own size. */
    private fun cell(column: Band, row: Band, isTiled: Boolean): List<SkinPatch> {
        val across = if (isTiled && column.isMiddle) column.tiles() else listOf(column)
        val down = if (isTiled && row.isMiddle) row.tiles() else listOf(row)
        return down.flatMap { y ->
            across.map { x ->
                SkinPatch(
                    SkinRect(x.pixelStart, y.pixelStart, x.pixelLength, y.pixelLength),
                    SkinRect(x.pointStart, y.pointStart, x.pointLength, y.pointLength),
                )
            }
        }
    }

    /** One axis of a cut: the piece's length in pixels, where the area starts and its length, and the cap's length. */
    private data class Axis(val pixels: Double, val start: Double, val points: Double, val cap: Double)

    /** A span of the piece and the span of the view it is drawn in, along one axis. */
    private data class Band(
        val pixelStart: Double,
        val pixelLength: Double,
        val pointStart: Double,
        val pointLength: Double,
        val isMiddle: Boolean,
        /** Pixels per point at the piece's own size. */
        val scale: Double,
    ) {
        /** The span filled with the piece's span at its own size, from the start; the last one cut short. */
        fun tiles(): List<Band> {
            val tile = pixelLength / scale
            val count = kotlin.math.ceil(pointLength / tile - EPSILON).toInt().coerceIn(1, MOST_TILES)
            return (0 until count).map { index ->
                val length = min(tile, pointLength - index * tile)
                copy(pointStart = pointStart + index * tile, pointLength = length, pixelLength = length * scale)
            }
        }
    }

    /** What a tile may be short of a whole one and still not need another: rounding, not a sliver. */
    private const val EPSILON = 1e-6

    /**
     * A guard against a piece's middle a pixel wide repeated across a whole screen: at most this many tiles along an
     * axis, so a layer draws no more than its square. Starship's panel on a tablet has 31 by 24.
     */
    private const val MOST_TILES = 256
}
