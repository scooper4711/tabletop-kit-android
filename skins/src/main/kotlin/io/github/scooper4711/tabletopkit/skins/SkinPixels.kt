package io.github.scooper4711.tabletopkit.skins

import kotlin.math.roundToInt

/** A rectangle in whole pixels, from its top left corner. */
data class PixelRect(val x: Int, val y: Int, val width: Int, val height: Int)

/** A patch as a display draws it: [source] in the piece's pixels, [destination] in the display's. */
data class PixelPatch(val source: PixelRect, val destination: PixelRect)

/**
 * Patches in whole pixels, which is what a display draws a picture in. Every cut is rounded, not every length: two
 * patches that meet in points meet on the same pixel, so none overlaps the other and no seam shows between them.
 */
object SkinPixels {
    /** [patches] at [density] display pixels per point; a patch that rounds to nothing is left out. */
    fun of(patches: List<SkinPatch>, density: Double): List<PixelPatch> = patches.mapNotNull { patch ->
        val source = rounded(patch.source, 1.0)
        val destination = rounded(patch.destination, density)
        val isEmpty = listOf(source.width, source.height, destination.width, destination.height).any { it <= 0 }
        if (isEmpty) null else PixelPatch(source, destination)
    }

    private fun rounded(rect: SkinRect, scale: Double): PixelRect {
        val left = (rect.x * scale).roundToInt()
        val top = (rect.y * scale).roundToInt()
        val right = ((rect.x + rect.width) * scale).roundToInt()
        val bottom = ((rect.y + rect.height) * scale).roundToInt()
        return PixelRect(left, top, right - left, bottom - top)
    }
}
