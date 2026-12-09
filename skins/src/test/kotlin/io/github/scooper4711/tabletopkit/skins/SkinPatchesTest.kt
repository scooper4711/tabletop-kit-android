package io.github.scooper4711.tabletopkit.skins

import kotlin.test.Test
import kotlin.test.assertEquals

class SkinPatchesTest {
    private val square = SkinSize(100.0, 100.0)

    @Test
    fun reachesPastTheViewByFractionsOfItsHeight() {
        val layer = layer(reach = SkinLayer.Reach(top = 0.25, bottom = 0.75, sides = 0.5))
        assertEquals(SkinRect(-10.0, -5.0, 120.0, 40.0), SkinPatches.area(SkinSize(100.0, 20.0), layer))
    }

    @Test
    fun anAreaWithoutReachIsTheView() {
        assertEquals(SkinRect(0.0, 0.0, 30.0, 20.0), SkinPatches.area(SkinSize(30.0, 20.0), layer()))
    }

    @Test
    fun coversTheAreaWithTheMiddleOfThePiece() {
        val patches = SkinPatches.of(SkinSize(200.0, 100.0), area(100.0, 100.0), layer(SkinLayer.Middle.COVERING))
        assertEquals(listOf(SkinPatch(SkinRect(50.0, 0.0, 100.0, 100.0), area(100.0, 100.0))), patches)
    }

    @Test
    fun stretchesTheEdgesAndTheMiddleBetweenCornersOfTheirOwnSize() {
        val layer = layer(caps = SkinLayer.Caps(0.2, 0.2))
        val patches = SkinPatches.of(square, area(300.0, 50.0), layer)
        assertEquals(9, patches.size)
        assertEquals(SkinPatch(SkinRect(0.0, 0.0, 20.0, 20.0), SkinRect(0.0, 0.0, 10.0, 10.0)), patches.first())
        assertEquals(SkinPatch(SkinRect(20.0, 20.0, 60.0, 60.0), SkinRect(10.0, 10.0, 280.0, 30.0)), patches[4])
        assertEquals(SkinPatch(SkinRect(80.0, 80.0, 20.0, 20.0), SkinRect(290.0, 40.0, 10.0, 10.0)), patches.last())
    }

    @Test
    fun drawsInTheAreaItReaches() {
        val patches = SkinPatches.of(square, SkinRect(-5.0, -2.0, 20.0, 10.0), layer())
        assertEquals(listOf(SkinPatch(SkinRect(0.0, 0.0, 100.0, 100.0), SkinRect(-5.0, -2.0, 20.0, 10.0))), patches)
    }

    @Test
    fun repeatsATiledMiddleAtItsOwnSizeAndCutsTheLastShort() {
        val patches = SkinPatches.of(square, area(120.0, 200.0), layer(SkinLayer.Middle.TILED, tallest = 50.0))
        // Tiles of 50 points: three across, the last 20 wide, and four down exactly.
        assertEquals(12, patches.size)
        assertEquals(SkinPatch(SkinRect(0.0, 0.0, 100.0, 100.0), SkinRect(0.0, 0.0, 50.0, 50.0)), patches.first())
        assertEquals(SkinPatch(SkinRect(0.0, 0.0, 40.0, 100.0), SkinRect(100.0, 150.0, 20.0, 50.0)), patches.last())
    }

    @Test
    fun tilesOnlyTheMiddleBetweenItsCaps() {
        val layer = layer(SkinLayer.Middle.TILED, caps = SkinLayer.Caps(0.25, 0.0), tallest = 50.0)
        val patches = SkinPatches.of(square, area(100.0, 50.0), layer)
        // Caps of 12.5 points; a middle of 75 in tiles of 25.
        assertEquals(listOf(0.0, 12.5, 37.5, 62.5, 87.5), patches.map { it.destination.x })
        assertEquals(SkinRect(25.0, 0.0, 50.0, 100.0), patches[1].source)
    }

    @Test
    fun leavesOutAMiddleThePieceDoesNotHave() {
        val patches = SkinPatches.of(SkinSize(40.0, 40.0), area(100.0, 40.0), layer(caps = SkinLayer.Caps(0.5, 0.0)))
        assertEquals(2, patches.size)
    }

    @Test
    fun drawsNothingOfAnEmptyPieceOrInAnEmptyArea() {
        assertEquals(emptyList(), SkinPatches.of(SkinSize(0.0, 10.0), area(10.0, 10.0), layer()))
        assertEquals(emptyList(), SkinPatches.of(square, area(0.0, 10.0), layer()))
    }

    private fun area(width: Double, height: Double) = SkinRect(0.0, 0.0, width, height)

    private fun layer(
        middle: SkinLayer.Middle = SkinLayer.Middle.STRETCHED,
        caps: SkinLayer.Caps = SkinLayer.Caps.NONE,
        tallest: Double = Double.POSITIVE_INFINITY,
        reach: SkinLayer.Reach = SkinLayer.Reach.NONE,
    ) = SkinLayer(SkinLayer.Paint.Piece("piece"), caps = caps, tallest = tallest, middle = middle, reach = reach)
}
