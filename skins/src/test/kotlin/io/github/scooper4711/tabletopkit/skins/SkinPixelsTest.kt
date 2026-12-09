package io.github.scooper4711.tabletopkit.skins

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkinPixelsTest {
    @Test
    fun neighborsShareTheirEdgeWhateverTheFractions() {
        // Parchment's panel: caps of 85.14 of 387 pixels, at 2.625 display pixels per point.
        val layer = SkinLayer(SkinLayer.Paint.Piece("panel"), caps = SkinLayer.Caps(0.22, 0.22), tallest = 174.0)
        val patches = SkinPatches.of(SkinSize(387.0, 387.0), SkinRect(0.0, 0.0, 401.3, 233.7), layer)
        val pixels = SkinPixels.of(patches, 2.625)
        val rows = pixels.groupBy { it.destination.y }.values
        rows.forEach { row ->
            row.zipWithNext().forEach { (left, right) ->
                assertEquals(left.destination.x + left.destination.width, right.destination.x)
                assertEquals(left.source.x + left.source.width, right.source.x)
            }
        }
        assertEquals(PixelRect(0, 0, 85, 85), pixels.first().source)
        assertEquals(1053, pixels.last().destination.let { it.x + it.width })
    }

    @Test
    fun tilesMeetWithoutSeams() {
        val layer = SkinLayer(SkinLayer.Paint.Piece("tile"), tallest = 43.2, middle = SkinLayer.Middle.TILED)
        val patches = SkinPatches.of(SkinSize(205.0, 205.0), SkinRect(0.0, 0.0, 1366.0, 100.0), layer)
        val pixels = SkinPixels.of(patches, 3.0).filter { it.destination.y == 0 }
        pixels.zipWithNext().forEach { (left, right) ->
            assertEquals(left.destination.x + left.destination.width, right.destination.x)
        }
        assertEquals(4098, pixels.last().destination.let { it.x + it.width })
    }

    @Test
    fun leavesOutAPatchThatRoundsToNothing() {
        val sliver = SkinPatch(SkinRect(0.0, 0.0, 0.2, 10.0), SkinRect(0.0, 0.0, 5.0, 5.0))
        val whole = SkinPatch(SkinRect(0.0, 0.0, 10.0, 10.0), SkinRect(0.0, 0.0, 5.0, 5.0))
        assertEquals(listOf(PixelPatch(PixelRect(0, 0, 10, 10), PixelRect(0, 0, 10, 10))),
                     SkinPixels.of(listOf(sliver, whole), 2.0))
        assertTrue(SkinPixels.of(emptyList(), 2.0).isEmpty())
    }
}
